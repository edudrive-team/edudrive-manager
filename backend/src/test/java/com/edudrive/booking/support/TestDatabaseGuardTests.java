package com.edudrive.booking.support;

import static org.assertj.core.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TestDatabaseGuardTests {
  @Test
  void acceptsDedicatedPostgresDatabase() {
    assertThatCode(
            () ->
                TestDatabaseGuard.requireTestUrl("jdbc:postgresql://127.0.0.1:5432/edudrive_test"))
        .doesNotThrowAnyException();
  }

  @Test
  void acceptsDedicatedDatabaseWithOptions() {
    assertThatCode(
            () ->
                TestDatabaseGuard.requireTestUrl(
                    "jdbc:postgresql://127.0.0.1:5432/edudrive_test?sslmode=disable"))
        .doesNotThrowAnyException();
  }

  @Test
  void refusesDevelopmentDatabase() {
    assertThatThrownBy(
            () -> TestDatabaseGuard.requireTestUrl("jdbc:postgresql://127.0.0.1:5432/edudrive"))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void refusesReplacementByH2() {
    assertThatThrownBy(() -> TestDatabaseGuard.requireTestUrl("jdbc:h2:mem:test"))
        .isInstanceOf(IllegalStateException.class);
  }
}
