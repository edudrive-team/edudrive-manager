package com.edudrive.administration.infrastructure.scheduling;

import com.edudrive.administration.application.service.StudentReminderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Relances quotidiennes, à 9 h à l'école par défaut ; edudrive.reminders.student-cron change l'heure
 * ("-" désactive la tâche).
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class StudentReminderScheduler {
  private static final Logger log = LoggerFactory.getLogger(StudentReminderScheduler.class);

  private final StudentReminderService reminders;

  public StudentReminderScheduler(StudentReminderService reminders) {
    this.reminders = reminders;
  }

  @Scheduled(
      cron = "${edudrive.reminders.student-cron:0 0 9 * * *}",
      zone = "${edudrive.planning.zone:Africa/Casablanca}")
  public void daily() {
    log.info("Relances des élèves : {} envoyée(s)", reminders.run());
  }
}
