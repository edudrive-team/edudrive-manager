package com.edudrive.packages.infrastructure.integration;

import com.edudrive.booking.domain.model.BookingException;
import com.edudrive.booking.domain.port.PackageLedger;
import com.edudrive.packages.application.service.PackageSettings.SchoolCalendar;
import com.edudrive.packages.domain.model.LedgerEntry;
import com.edudrive.packages.domain.model.StudentPackage;
import com.edudrive.packages.domain.port.PackageLedgerEntries;
import com.edudrive.packages.domain.port.StudentPackages;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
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
 *   <li>Une seule clôture par leçon (release OU settle), garantie aussi par un index unique.
 * </ul>
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class PackageLedgerAdapter implements PackageLedger {
  private final StudentPackages packages;
  private final PackageLedgerEntries ledger;
  private final SchoolCalendar calendar;
  private final Clock clock;

  public PackageLedgerAdapter(
      StudentPackages packages, PackageLedgerEntries ledger, SchoolCalendar calendar, Clock clock) {
    this.packages = packages;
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
                () ->
                    insufficient("NO_ACTIVE_PACKAGE", "Aucun forfait attribué à cet élève."));
    if (alreadyDone(command, LedgerEntry.Type.HOLD, lesson)) return;
    if (ledger.findHold(lesson).isPresent())
      throw BookingException.conflict("LESSON_ALREADY_HELD", "Cette leçon a déjà une retenue.");
    if (!authorizedOverdraft && pkg.usableMinutes(calendar.today()) < minutes)
      throw insufficient("INSUFFICIENT_MINUTES", "Solde du forfait insuffisant.");

    packages.update(pkg.hold(minutes));
    record(
        pkg, LedgerEntry.Type.HOLD, -minutes, lesson, command,
        authorizedOverdraft ? "Retenue sous dérogation de solde" : "Retenue de leçon",
        authorizedOverdraft);
  }

  @Override
  public void release(UUID lesson, UUID student, UUID command) {
    var hold = requireHold(lesson, student);
    var pkg = lock(hold);
    if (alreadyDone(command, LedgerEntry.Type.RELEASE, lesson)) return;
    requireOpen(lesson);

    packages.update(pkg.release(-hold.minutesDelta()));
    record(pkg, LedgerEntry.Type.RELEASE, -hold.minutesDelta(), lesson, command,
        "Retenue libérée", false);
  }

  @Override
  public void settle(
      UUID lesson, UUID student, int billedMinutes, UUID command, boolean authorizedOverdraft) {
    if (billedMinutes < 0) throw BookingException.invalid("Durée facturée invalide.");
    var hold = requireHold(lesson, student);
    var pkg = lock(hold);
    if (alreadyDone(command, LedgerEntry.Type.SETTLE, lesson)) return;
    requireOpen(lesson);

    int held = -hold.minutesDelta();
    if (!pkg.canSettle(held, billedMinutes, authorizedOverdraft, calendar.today()))
      throw insufficient(
          "INSUFFICIENT_MINUTES",
          "Dépassement de " + (billedMinutes - held)
              + " minutes non couvert : solde insuffisant, nouvelle dérogation requise.");

    packages.update(pkg.settle(held, billedMinutes));
    record(
        pkg, LedgerEntry.Type.SETTLE, held - billedMinutes, lesson, command,
        billedMinutes + " min facturées (retenue " + held + " min)",
        authorizedOverdraft);
  }

  // --- Outils ---

  private LedgerEntry requireHold(UUID lesson, UUID student) {
    return ledger
        .findHold(lesson)
        .filter(h -> packages.findForUpdate(h.studentPackageId())
            .map(p -> p.studentId().equals(student))
            .orElse(false))
        .orElseThrow(
            () -> BookingException.conflict("NO_HOLD", "Aucune retenue pour cette leçon."));
  }

  /** Verrouille le forfait qui porte la retenue, même s'il a été remplacé depuis. */
  private StudentPackage lock(LedgerEntry hold) {
    return packages.findForUpdate(hold.studentPackageId()).orElseThrow();
  }

  private void requireOpen(UUID lesson) {
    if (ledger.findClosure(lesson).isPresent())
      throw BookingException.conflict(
          "LESSON_ALREADY_CLOSED", "Cette leçon a déjà été libérée ou réglée.");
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

  private void record(
      StudentPackage pkg, LedgerEntry.Type type, int delta, UUID lesson, UUID command,
      String reason, boolean overdraft) {
    ledger.append(
        new LedgerEntry(
            UUID.randomUUID(), pkg.id(), type, delta, lesson, command, reason, null,
            clock.instant(), overdraft));
  }

  private static BookingException insufficient(String code, String message) {
    return new BookingException(BookingException.Kind.INSUFFICIENT_BALANCE, code, message);
  }
}
