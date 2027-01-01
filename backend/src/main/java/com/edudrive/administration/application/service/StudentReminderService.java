package com.edudrive.administration.application.service;

import com.edudrive.administration.domain.model.AuditEntry;
import com.edudrive.administration.domain.model.ReminderCase;
import com.edudrive.administration.domain.model.ReminderNeed;
import com.edudrive.administration.domain.port.AuditTrail;
import com.edudrive.administration.domain.port.ReminderLog;
import com.edudrive.administration.domain.port.ReminderNotifier;
import com.edudrive.administration.domain.port.ReminderSource;
import com.edudrive.packages.application.service.PackageSettings.SchoolCalendar;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Relances des élèves (cahier §3.1.5, §3.3.1, §3.3.2) selon le calendrier de l'école. Le suivi, la
 * notification et la trace d'une relance sont validés ensemble ; rejouer la tâche ne renvoie rien.
 */
@Service
public class StudentReminderService {
  private static final Logger log = LoggerFactory.getLogger(StudentReminderService.class);

  private final List<ReminderSource> sources;
  private final ReminderLog reminders;
  private final ReminderNotifier notifier;
  private final SchoolSettingsService settings;
  private final SchoolCalendar calendar;
  private final AuditTrail audit;
  private final TransactionTemplate transaction;

  public StudentReminderService(
      List<ReminderSource> sources, ReminderLog reminders, ReminderNotifier notifier,
      SchoolSettingsService settings, SchoolCalendar calendar, AuditTrail audit,
      PlatformTransactionManager transactions) {
    this.sources = sources;
    this.reminders = reminders;
    this.notifier = notifier;
    this.settings = settings;
    this.calendar = calendar;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
  }

  /** Renvoie le nombre de relances envoyées. Une erreur n'empêche pas les autres relances. */
  public int run() {
    var school = settings.current();
    List<Integer> days = school.reminderDays();
    if (days.isEmpty()) return 0; // arrêtées par l'administrateur
    LocalDate today = calendar.today();
    var students = reminders.activeStudents();
    int sent = 0;
    for (var source : sources) {
      List<ReminderNeed> needs;
      try {
        needs =
            source.needs(today, school, students).stream()
                .filter(n -> students.contains(n.studentId()))
                .toList();
        transaction.executeWithoutResult(t -> reminders.closeResolved(source.kinds(), needs, today));
      } catch (RuntimeException e) {
        log.error("Relances {} impossibles aujourd'hui", source.kinds(), e);
        continue;
      }
      for (var need : needs) {
        try {
          if (Boolean.TRUE.equals(transaction.execute(t -> remind(need, days, today)))) sent++;
        } catch (RuntimeException e) {
          log.error("Relance {} impossible pour l'élève {}", need.kind(), need.studentId(), e);
        }
      }
    }
    return sent;
  }

  private boolean remind(ReminderNeed need, List<Integer> days, LocalDate today) {
    var current = reminders.open(need, today);
    var due = current.stepDue(days, today);
    if (due.isEmpty()) return false;
    int step = due.getAsInt();
    var channel = ReminderCase.channelOf(step);
    if (!reminders.record(current.id(), step, channel)) return false;
    notifier.send(
        need.studentId(), channel, need.kind().eventType(), need.title(), need.body(),
        "m1-reminder:" + current.id() + ":" + step);
    audit.record(
        new AuditEntry(
            null, "REMINDERS", "STUDENT_REMINDED", "USER", need.studentId().toString(), null,
            Map.of(
                "kind", need.kind().name(), "step", step + 1, "channel", channel.name(),
                "openedOn", current.openedOn().toString())));
    return true;
  }
}
