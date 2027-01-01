package com.edudrive.packages.application.service;

import com.edudrive.administration.application.service.SchoolSettingsService;
import com.edudrive.packages.application.service.PackageSettings.SchoolCalendar;
import com.edudrive.packages.domain.model.*;
import com.edudrive.packages.domain.port.PackageLedgerEntries;
import com.edudrive.packages.domain.port.PackageOffers;
import com.edudrive.packages.domain.port.StudentPackages;
import com.edudrive.packages.domain.port.StudentPackages.Overview;
import com.edudrive.security.ApiException;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.port.StudentProfiles;
import com.edudrive.users.domain.port.UserAccounts;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Supplier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Attribution, solde, prolongation et ajustement des forfaits (cahier §3.3.2 et §3.1.5). */
@Service
public class PackageService {
  static final int MAX_START_DELAY_DAYS = 365;

  /** Forfait prêt à afficher : offre d'origine, statut réel du jour et alertes. */
  public record PackageDetails(
      StudentPackage pkg, PackageOffer offer, PackageStatus status, Set<PackageAlert> alerts) {}

  public record OverviewPage(
      List<OverviewRow> items, long total, int page, int size) {}

  public record OverviewRow(UUID studentId, String firstName, String lastName, PackageDetails pkg) {}

  private final StudentPackages packages;
  private final PackageOffers offers;
  private final PackageLedgerEntries ledger;
  private final UserAccounts users;
  private final StudentProfiles profiles;
  private final PackageAudit audit;
  private final SchoolCalendar calendar;
  private final SchoolSettingsService settings;
  private final Clock clock;
  private final TransactionTemplate transaction;

  public PackageService(
      StudentPackages packages,
      PackageOffers offers,
      PackageLedgerEntries ledger,
      UserAccounts users,
      StudentProfiles profiles,
      PackageAudit audit,
      SchoolCalendar calendar,
      SchoolSettingsService settings,
      Clock clock,
      PlatformTransactionManager transactions) {
    this.packages = packages;
    this.offers = offers;
    this.ledger = ledger;
    this.users = users;
    this.profiles = profiles;
    this.audit = audit;
    this.calendar = calendar;
    this.settings = settings;
    this.clock = clock;
    this.transaction = new TransactionTemplate(transactions);
  }

  // --- Lecture ---

  public Optional<PackageDetails> current(UUID studentId) {
    return transaction.execute(t -> packages.findActive(studentId).map(this::details));
  }

  public List<PackageDetails> history(UUID studentId) {
    requireStudent(studentId);
    return transaction.execute(
        t -> packages.history(studentId).stream().map(this::details).toList());
  }

  public List<LedgerEntry> ledgerOf(UUID studentId, UUID packageId) {
    return transaction.execute(
        t -> {
          owned(studentId, packages.findForUpdate(packageId));
          return ledger.ofPackage(packageId, 200);
        });
  }

  /** Mouvements du forfait en cours, pour l'élève lui-même. */
  public List<LedgerEntry> myLedger(UUID studentId) {
    return current(studentId).map(d -> ledger.ofPackage(d.pkg().id(), 200)).orElse(List.of());
  }

  /** Suivi des soldes de tous les élèves, filtré par alerte (§3.3.2). */
  public OverviewPage overview(PackageAlert alert, int page, int size) {
    LocalDate today = calendar.today();
    var limits = limits();
    int low = limits.lowBalanceMinutes();
    int within = limits.expiringWithinDays();
    List<Overview> rows = packages.overview(alert, today, low, within, page, size);
    Map<UUID, PackageOffer> offerCache = new HashMap<>();
    var items =
        rows.stream()
            .map(
                r ->
                    new OverviewRow(
                        r.studentId(),
                        r.firstName(),
                        r.lastName(),
                        details(
                            r.pkg(),
                            offerCache.computeIfAbsent(
                                r.pkg().offerId(), id -> offers.find(id).orElseThrow()),
                            today,
                            limits)))
            .toList();
    return new OverviewPage(items, packages.countOverview(alert, today, low, within), page, size);
  }

  // --- Écritures ---

  /**
   * Attribue un forfait du catalogue. Un forfait encore utilisable bloque l'attribution (le
   * prolonger ou l'ajuster) ; un forfait expiré ou épuisé est clos automatiquement.
   */
  public PackageDetails assign(UUID actor, UUID studentId, UUID offerId, LocalDate startsOn) {
    return conflictOnDuplicate(
        () ->
            transaction.execute(
                t -> {
                  users.findForUpdate(studentId); // une attribution à la fois par élève
                  requireStudent(studentId);
                  String category =
                      profiles.find(studentId).orElseThrow().licenseCategory();
                  var offer =
                      offers
                          .find(offerId)
                          .orElseThrow(() -> notFound("Forfait du catalogue"));
                  if (!offer.active())
                    throw invalid("OFFER_INACTIVE", "Ce forfait n'est plus proposé.");
                  if (!offer.licenseCategory().equals(category))
                    throw invalid(
                        "OFFER_CATEGORY_MISMATCH",
                        "Forfait de catégorie " + offer.licenseCategory() + ", élève en "
                            + category + ".");
                  LocalDate today = calendar.today();
                  LocalDate start = startsOn == null ? today : startsOn;
                  if (start.isBefore(today))
                    throw invalid("START_IN_PAST", "Le forfait ne peut pas commencer dans le passé.");
                  if (start.isAfter(today.plusDays(MAX_START_DELAY_DAYS)))
                    throw invalid("START_TOO_FAR", "Le forfait doit commencer dans l'année.");

                  packages
                      .findActiveForUpdate(studentId)
                      .ifPresent(
                          old -> {
                            var status = old.effectiveStatus(today);
                            if (status == PackageStatus.ACTIVE)
                              throw conflict(
                                  "ACTIVE_PACKAGE_EXISTS",
                                  "L'élève a déjà un forfait utilisable : le prolonger ou"
                                      + " l'ajuster.");
                            packages.update(rule(() -> old.closeAs(status)));
                          });

                  var pkg =
                      new StudentPackage(
                          UUID.randomUUID(),
                          studentId,
                          offer.id(),
                          PackageStatus.ACTIVE,
                          start,
                          start.plusDays(offer.validityDays() - 1L),
                          offer.drivingMinutes(),
                          0,
                          0,
                          offer.mockExams(),
                          0,
                          0);
                  packages.create(pkg);
                  ledger.append(
                      entry(pkg.id(), LedgerEntry.Type.CREDIT, pkg.totalMinutes(), null,
                          "Attribution : " + offer.name(), actor));
                  audit.record(
                      actor, "PACKAGE_ASSIGNED", "STUDENT_PACKAGE", pkg.id(), null,
                      Map.of(
                          "studentId", studentId.toString(),
                          "offer", offer.name(),
                          "totalMinutes", pkg.totalMinutes(),
                          "expiresOn", pkg.expiresOn().toString()));
                  return details(pkg, offer, today, limits());
                }));
  }

  /** Prolongation de validité, motif obligatoire et tracé. */
  public PackageDetails extend(
      UUID actor, UUID studentId, UUID packageId, LocalDate newExpiry, String reason) {
    return transaction.execute(
        t -> {
          var before = owned(studentId, packages.findForUpdate(packageId));
          var after = rule(() -> before.extendTo(newExpiry, calendar.today()));
          packages.update(after);
          audit.record(
              actor, "PACKAGE_EXTENDED", "STUDENT_PACKAGE", packageId,
              Map.of("expiresOn", before.expiresOn().toString()),
              Map.of("expiresOn", newExpiry.toString(), "reason", reason));
          return details(packages.findForUpdate(packageId).orElseThrow());
        });
  }

  /**
   * Ajout ou retrait d'heures, motif obligatoire. La clé d'idempotence évite qu'un double envoi
   * (double clic, réseau) ajoute deux fois les mêmes heures.
   */
  public PackageDetails adjust(
      UUID actor, UUID studentId, UUID packageId, int deltaMinutes, String reason,
      UUID commandId) {
    try {
      return transaction.execute(
          t ->
              replay(studentId, packageId, deltaMinutes, reason, commandId)
                  .orElseGet(
                      () -> {
                        var before = owned(studentId, packages.findForUpdate(packageId));
                        if (before.status() != PackageStatus.ACTIVE)
                          throw conflict("PACKAGE_CLOSED", "Forfait clos : ajustement impossible.");
                        var after = rule(() -> before.adjust(deltaMinutes));
                        packages.update(after);
                        ledger.append(
                            entry(packageId, LedgerEntry.Type.ADJUST, deltaMinutes, commandId,
                                reason, actor));
                        audit.record(
                            actor, "PACKAGE_ADJUSTED", "STUDENT_PACKAGE", packageId,
                            Map.of("totalMinutes", before.totalMinutes()),
                            Map.of(
                                "totalMinutes", after.totalMinutes(),
                                "deltaMinutes", deltaMinutes,
                                "reason", reason));
                        return details(packages.findForUpdate(packageId).orElseThrow());
                      }));
    } catch (DataIntegrityViolationException sameKeyAtTheSameTime) {
      // Même clé envoyée deux fois en parallèle : la première a gagné, on renvoie son résultat.
      return transaction.execute(
          t -> replay(studentId, packageId, deltaMinutes, reason, commandId).orElseThrow());
    }
  }

  private Optional<PackageDetails> replay(
      UUID studentId, UUID packageId, int delta, String reason, UUID commandId) {
    return ledger
        .findByCommand(commandId)
        .map(
            done -> {
              boolean same =
                  done.type() == LedgerEntry.Type.ADJUST
                      && done.studentPackageId().equals(packageId)
                      && done.minutesDelta() == delta
                      && Objects.equals(done.reason(), reason);
              if (!same)
                throw conflict(
                    "IDEMPOTENCY_KEY_REUSED", "Cette clé a déjà servi pour une autre opération.");
              return details(owned(studentId, packages.findForUpdate(packageId)));
            });
  }

  // --- Outils ---

  private PackageDetails details(StudentPackage pkg) {
    return details(pkg, offers.find(pkg.offerId()).orElseThrow(), calendar.today(), limits());
  }

  /** Seuils d'alerte réglés par l'admin dans la configuration de l'auto-école. */
  private AlertThresholds limits() {
    var s = settings.current();
    return new AlertThresholds(s.lowBalanceMinutes(), s.expiringWithinDays());
  }

  private PackageDetails details(
      StudentPackage pkg, PackageOffer offer, LocalDate today, AlertThresholds limits) {
    return new PackageDetails(pkg, offer, pkg.effectiveStatus(today), pkg.alerts(today, limits));
  }

  private LedgerEntry entry(
      UUID packageId, LedgerEntry.Type type, int delta, UUID commandId, String reason, UUID actor) {
    return new LedgerEntry(
        UUID.randomUUID(), packageId, type, delta, null, commandId, reason, actor, clock.instant());
  }

  private void requireStudent(UUID studentId) {
    users
        .findById(studentId)
        .filter(u -> u.role() == UserRole.STUDENT)
        .orElseThrow(() -> notFound("Élève"));
  }

  /** Le forfait doit appartenir à l'élève de l'adresse : pas de modification croisée. */
  private static StudentPackage owned(UUID studentId, Optional<StudentPackage> pkg) {
    return pkg.filter(p -> p.studentId().equals(studentId))
        .orElseThrow(() -> notFound("Forfait"));
  }

  private static StudentPackage rule(Supplier<StudentPackage> change) {
    try {
      return change.get();
    } catch (PackageRuleException e) {
      throw conflict(e.getCode(), e.getMessage());
    }
  }

  private static <T> T conflictOnDuplicate(Supplier<T> work) {
    try {
      return work.get();
    } catch (DataIntegrityViolationException e) {
      throw conflict("ACTIVE_PACKAGE_EXISTS", "L'élève a déjà un forfait actif.");
    }
  }

  private static ApiException invalid(String code, String message) {
    return new ApiException(ApiException.Kind.INVALID, code, message);
  }

  private static ApiException conflict(String code, String message) {
    return new ApiException(ApiException.Kind.CONFLICT, code, message);
  }

  private static ApiException notFound(String what) {
    return new ApiException(ApiException.Kind.NOT_FOUND, "NOT_FOUND", what + " introuvable.");
  }
}
