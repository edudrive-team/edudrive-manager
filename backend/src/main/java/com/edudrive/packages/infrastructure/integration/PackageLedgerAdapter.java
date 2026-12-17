package com.edudrive.packages.infrastructure.integration;

import com.edudrive.booking.domain.model.BookingException;
import com.edudrive.booking.domain.port.PackageLedger;
import com.edudrive.packages.application.service.PackageSettings.SchoolCalendar;
import com.edudrive.packages.domain.model.LedgerEntry;
import com.edudrive.packages.domain.model.PackageHold;
import com.edudrive.packages.domain.model.PackageRuleException;
import com.edudrive.packages.domain.model.StudentPackage;
import com.edudrive.packages.domain.port.PackageHolds;
import com.edudrive.packages.domain.port.PackageLedgerEntries;
import com.edudrive.packages.domain.port.StudentPackages;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Port PackageLedger de M2 (docs/api/planning-core.md).
 *
 * <ul>
 *   <li>Même transaction que M2 : MANDATORY refuse tout appel hors transaction, et rien ici n'ouvre
 *       de transaction séparée ni ne commite. Si la réservation échoue, la retenue est annulée.
 *   <li>Verrou : chaque écriture commence par SELECT ... FOR UPDATE sur le forfait de l'élève.
 *   <li>Idempotence : un commandId déjà enregistré ne produit aucun second effet.
 *   <li>État de la retenue dans package_holds (une ligne par leçon, une seule clôture) ;
 *       historique des mouvements dans package_ledger_entries.
 * </ul>
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class PackageLedgerAdapter implements PackageLedger {
  private final StudentPackages packages;
  private final PackageHolds holds;
  private final PackageLedgerEntries ledger;
  private final SchoolCalendar calendar;
  private final Clock clock;

  public PackageLedgerAdapter(
      StudentPackages packages,
      PackageHolds holds,
      PackageLedgerEntries ledger,
      SchoolCalendar calendar,
      Clock clock) {
    this.packages = packages;
    this.holds = holds;
    this.ledger = ledger;
    this.calendar = calendar;
    this.clock = clock;
  }

  /** Lecture sans verrou : M2 revérifie sous verrou au moment de retenir. */
  @Override
  @Transactional(propagation = Propagation.SUPPORTS, readOnly = true)
  public int availableMinutes(UUID student) {
    return packages.findActive(student).map(p -> p.usableMinutes(calendar.today())).orElse(0);
  }

  @Override
  public void hold(
      UUID lesson, UUID student, int minutes, UUID command, boolean authorizedOverdraft) {
    if (minutes <= 0) throw BookingException.invalid("Durée à retenir invalide.");
    var pkg =
        packages
            .findActiveForUpdate(student)
            .orElseThrow(
                () -> insufficient("NO_ACTIVE_PACKAGE", "Aucun forfait attribué à cet élève."));
    if (alreadyDone(command, LedgerEntry.Type.HOLD, lesson)) return;
    if (holds.find(lesson).isPresent())
      throw BookingException.conflict("LESSON_ALREADY_HELD", "Cette leçon a déjà une retenue.");
    if (!authorizedOverdraft && pkg.usableMinutes(calendar.today()) < minutes)
      throw insufficient("INSUFFICIENT_MINUTES", "Solde du forfait insuffisant.");

    var now = clock.instant();
    holds.create(PackageHold.open(lesson, pkg.id(), minutes, authorizedOverdraft, now));
    packages.update(pkg.hold(minutes));
    record(pkg, LedgerEntry.Type.HOLD, -minutes, lesson, command,
        authorizedOverdraft ? "Retenue sous dérogation de solde" : "Retenue de leçon");
  }

  @Override
  public void release(UUID lesson, UUID student, UUID command) {
    var hold = requireHold(lesson, student);
    var pkg = lock(hold);
    if (alreadyDone(command, LedgerEntry.Type.RELEASE, lesson)) return;
    var closed = rule(() -> hold.release(clock.instant()));

    holds.close(closed);
    packages.update(pkg.release(hold.heldMinutes()));
    record(pkg, LedgerEntry.Type.RELEASE, hold.heldMinutes(), lesson, command, "Retenue libérée");
  }

  @Override
  public void settle(
      UUID lesson, UUID student, int billedMinutes, UUID command, boolean authorizedOverdraft) {
    if (billedMinutes < 0) throw BookingException.invalid("Durée facturée invalide.");
    var hold = requireHold(lesson, student);
    var pkg = lock(hold);
    if (alreadyDone(command, LedgerEntry.Type.SETTLE, lesson)) return;
    var closed = rule(() -> hold.settle(billedMinutes, clock.instant()));

    int held = hold.heldMinutes();
    // La dérogation de la retenue couvre jusqu'au volume retenu ; au-delà, il en faut une nouvelle.
    if (!pkg.canSettle(held, billedMinutes, authorizedOverdraft, calendar.today()))
      throw insufficient(
          "INSUFFICIENT_MINUTES",
          "Dépassement de " + (billedMinutes - held)
              + " minutes non couvert : solde insuffisant, nouvelle dérogation requise.");

    holds.close(closed);
    packages.update(pkg.settle(held, billedMinutes));
    record(pkg, LedgerEntry.Type.SETTLE, held - billedMinutes, lesson, command,
        billedMinutes + " min facturées (retenue " + held + " min)"
            + (authorizedOverdraft ? ", dépassement autorisé" : ""));
  }

  // --- Outils ---

  /** Retenue de la leçon, appartenant bien à cet élève. */
  private PackageHold requireHold(UUID lesson, UUID student) {
    return holds
        .find(lesson)
        .filter(
            h ->
                packages
                    .findForUpdate(h.studentPackageId())
                    .map(p -> p.studentId().equals(student))
                    .orElse(false))
        .orElseThrow(
            () -> BookingException.conflict("NO_HOLD", "Aucune retenue pour cette leçon."));
  }

  /** Verrouille le forfait qui porte la retenue, même s'il a été remplacé depuis. */
  private StudentPackage lock(PackageHold hold) {
    return packages.findForUpdate(hold.studentPackageId()).orElseThrow();
  }

  /** Même commande déjà appliquée : aucun second effet. Commande réutilisée ailleurs : refus. */
  private boolean alreadyDone(UUID command, LedgerEntry.Type type, UUID lesson) {
    Optional<LedgerEntry> done = ledger.findByCommand(command);
    if (done.isEmpty()) return false;
    if (done.get().type() != type || !lesson.equals(done.get().lessonId()))
      throw BookingException.conflict(
          "COMMAND_ALREADY_USED", "Cette commande a déjà servi à une autre opération.");
    return true;
  }

  private static PackageHold rule(Supplier<PackageHold> change) {
    try {
      return change.get();
    } catch (PackageRuleException e) {
      throw BookingException.conflict(e.getCode(), e.getMessage());
    }
  }

  private void record(
      StudentPackage pkg, LedgerEntry.Type type, int delta, UUID lesson, UUID command,
      String reason) {
    ledger.append(
        new LedgerEntry(
            UUID.randomUUID(), pkg.id(), type, delta, lesson, command, reason, null,
            clock.instant()));
  }

  private static BookingException insufficient(String code, String message) {
    return new BookingException(BookingException.Kind.INSUFFICIENT_BALANCE, code, message);
  }
}
