package com.edudrive.packages.application.service;

import jakarta.validation.constraints.Min;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/** Réglages des forfaits et date du jour dans le fuseau de l'école (même réglage que M2). */
public final class PackageSettings {
  private PackageSettings() {}

  /** Seuils des alertes §3.1.5, modifiables sous edudrive.packages. */
  @Validated
  @ConfigurationProperties("edudrive.packages")
  public record Alerts(
      @DefaultValue("120") @Min(0) int lowBalanceMinutes,
      @DefaultValue("14") @Min(0) int expiringWithinDays) {}

  @Configuration
  @EnableConfigurationProperties(Alerts.class)
  static class Registration {}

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
