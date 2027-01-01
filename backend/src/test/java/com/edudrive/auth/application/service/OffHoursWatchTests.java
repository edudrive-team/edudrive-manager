package com.edudrive.auth.application.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.edudrive.administration.application.service.SchoolSettingsService;
import com.edudrive.administration.domain.model.AuditEntry;
import com.edudrive.administration.domain.model.OpeningHours;
import com.edudrive.administration.domain.model.SchoolSettings;
import com.edudrive.administration.domain.port.AuditTrail;
import com.edudrive.auth.domain.port.OffHoursAlert;
import com.edudrive.users.domain.model.LoginGuard;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.model.UserStatus;
import java.time.*;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

class OffHoursWatchTests {
  private final SchoolSettingsService settings = mock(SchoolSettingsService.class);
  private final AuditTrail trail = mock(AuditTrail.class);
  private final OffHoursAlert alert = mock(OffHoursAlert.class);
  private final StaticListableBeanFactory beans = new StaticListableBeanFactory();

  OffHoursWatchTests() {
    var hours =
        new OpeningHours(Map.of(DayOfWeek.MONDAY, List.of(
            new OpeningHours.TimeRange(LocalTime.of(8, 0), LocalTime.of(19, 0)))));
    when(settings.current()).thenReturn(
        new SchoolSettings("École", null, null, null, hours, Set.of(), 120, 14, List.of(), List.of(),
            Instant.EPOCH, null, 0));
  }

  private static UserAccount user(UserRole role) {
    return new UserAccount(UUID.randomUUID(), "a@b.test", null, "x", "A", "B", role,
        UserStatus.ACTIVE, LoginGuard.CLEAR, 0);
  }

  /**
   * Lundi 10 juin 2030. Fuseau fixe +01:00 : le test vérifie que le fuseau configuré est utilisé,
   * sans dépendre des règles futures de l'heure marocaine (qui changent, ramadan compris).
   */
  private OffHoursWatch at(String utcInstant) {
    return new OffHoursWatch(settings, trail, beans.getBeanProvider(OffHoursAlert.class), Clock.fixed(Instant.parse(utcInstant), ZoneOffset.UTC),
        "+01:00");
  }

  @Test
  void usesTheSchoolTimeZoneNotUtc() {
    // 07:30 UTC = 08:30 à l'école : ouvert, alors qu'en UTC ce serait avant l'ouverture.
    at("2030-06-10T07:30:00Z").loggedIn(user(UserRole.SECRETARY));
    verifyNoInteractions(trail);
  }

  @Test
  void staffLoginAfterClosingIsTraced() {
    var admin = user(UserRole.ADMIN);
    at("2030-06-10T18:00:00Z").loggedIn(admin); // 19:00 à l'école : fermeture exclue
    var entry = ArgumentCaptor.forClass(AuditEntry.class);
    verify(trail).record(entry.capture());
    assertThat(entry.getValue().action()).isEqualTo("OFF_HOURS_ACCESS");
    assertThat(entry.getValue().actor()).isEqualTo(admin.id());
    assertThat(entry.getValue().newValues())
        .containsEntry("localTime", "2030-06-10T19:00")
        .containsEntry("day", "MONDAY")
        .containsEntry("role", "ADMIN");
  }

  @Test
  void administratorsAreAlertedWhenEmailsAreConfigured() {
    beans.addBean("alert", alert);
    at("2030-06-10T18:00:00Z").loggedIn(user(UserRole.SECRETARY));
    verify(alert).raise(
        new OffHoursAlert.Login("A B", UserRole.SECRETARY, LocalDateTime.of(2030, 6, 10, 19, 0)));
    at("2030-06-10T07:30:00Z").loggedIn(user(UserRole.SECRETARY)); // ouvert
    verifyNoMoreInteractions(alert);
  }

  @Test
  void closedDayIsOffHoursForEveryStaffRole() {
    for (var role : List.of(UserRole.ADMIN, UserRole.SECRETARY, UserRole.INSTRUCTOR))
      at("2030-06-11T10:00:00Z").loggedIn(user(role)); // mardi : fermé dans ce réglage
    verify(trail, times(3)).record(any());
  }

  @Test
  void studentsAreNeverTraced() {
    at("2030-06-11T02:00:00Z").loggedIn(user(UserRole.STUDENT));
    verifyNoInteractions(trail, settings);
  }

  @Test
  void aFailureNeverBlocksTheLogin() {
    when(settings.current()).thenThrow(new IllegalStateException("base indisponible"));
    assertThatCode(() -> at("2030-06-11T02:00:00Z").loggedIn(user(UserRole.ADMIN))).doesNotThrowAnyException();
    verifyNoInteractions(trail);
  }
}
