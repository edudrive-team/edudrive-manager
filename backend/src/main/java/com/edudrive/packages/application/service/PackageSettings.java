package com.edudrive.packages.application.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Date du jour dans le fuseau de l'école (même réglage que M2). Les seuils d'alerte sont dans la
 * configuration de l'auto-école (SchoolSettingsService).
 */
public final class PackageSettings {
  private PackageSettings() {}

  /** Un forfait expire à la fin d'une journée de l'école, pas d'une journée UTC. */
  @Component
  public static class SchoolCalendar {
    private final Clock clock;
    private final ZoneId zone;

    public SchoolCalendar(
        Clock clock, @Value("${edudrive.planning.zone:Africa/Casablanca}") String zone) {
      this.clock = clock;
      this.zone = ZoneId.of(zone);
    }

    public LocalDate today() {
      return LocalDate.now(clock.withZone(zone));
    }
  }
}
