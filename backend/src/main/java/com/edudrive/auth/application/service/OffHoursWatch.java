package com.edudrive.auth.application.service;

import com.edudrive.administration.application.service.SchoolSettingsService;
import com.edudrive.administration.domain.model.AuditEntry;
import com.edudrive.administration.domain.port.AuditTrail;
import com.edudrive.auth.domain.port.OffHoursAlert;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.model.UserRole;
import java.time.Clock;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Détection des accès hors horaires (cahier §3.4.1) : une connexion du personnel en dehors des
 * horaires d'ouverture laisse la trace OFF_HOURS_ACCESS et prévient les administrateurs par email. Simple
 * signalement : la connexion reste
 * autorisée, et une erreur ici ne la bloque jamais. Les élèves ne sont pas concernés.
 */
@Component
public class OffHoursWatch {
  private static final Logger log = LoggerFactory.getLogger(OffHoursWatch.class);

  private final SchoolSettingsService settings;
  private final AuditTrail trail;
  private final ObjectProvider<OffHoursAlert> alerts;
  private final Clock clock;
  private final ZoneId zone;

  public OffHoursWatch(
      SchoolSettingsService settings,
      AuditTrail trail,
      ObjectProvider<OffHoursAlert> alerts,
      Clock clock,
      @Value("${edudrive.planning.zone:Africa/Casablanca}") String zone) {
    this.settings = settings;
    this.trail = trail;
    this.alerts = alerts;
    this.clock = clock;
    this.zone = ZoneId.of(zone);
  }

  /** Appelé une fois par connexion réussie (pas au rafraîchissement du jeton). */
  public void loggedIn(UserAccount user) {
    if (user.role() == UserRole.STUDENT) return;
    try {
      ZonedDateTime local = ZonedDateTime.now(clock).withZoneSameInstant(zone);
      var hours = settings.current().openingHours();
      if (hours.isOpen(local.getDayOfWeek(), local.toLocalTime())) return;
      trail.record(
          new AuditEntry(
              user.id(), "AUTH", "OFF_HOURS_ACCESS", "USER", user.id().toString(), null,
              Map.of(
                  "role", user.role().name(),
                  "localTime", local.toLocalDateTime().truncatedTo(ChronoUnit.MINUTES).toString(),
                  "day", local.getDayOfWeek().name())));
      // Absent si les emails ne sont pas configurés : la trace suffit alors.
      alerts.ifAvailable(
          a ->
              a.raise(
                  new OffHoursAlert.Login(
                      user.firstName() + " " + user.lastName(), user.role(), local.toLocalDateTime())));
    } catch (RuntimeException e) {
      log.warn("Contrôle des horaires impossible pour {} : connexion laissée passer", user.id(), e);
    }
  }
}
