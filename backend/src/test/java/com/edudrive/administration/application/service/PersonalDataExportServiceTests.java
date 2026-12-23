package com.edudrive.administration.application.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.edudrive.administration.domain.port.AuditLog;
import com.edudrive.administration.domain.port.AuditTrail;
import com.edudrive.administration.domain.port.PersonalDataContributor;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.port.UserAccounts;
import java.time.Clock;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.Test;

class PersonalDataExportServiceTests {
  private final UserAccounts users = mock(UserAccounts.class);
  private final AuditLog log = mock(AuditLog.class);
  private final AuditTrail trail = mock(AuditTrail.class);

  private PersonalDataExportService service(List<PersonalDataContributor> contributors) {
    return new PersonalDataExportService(contributors, users, log, trail, Clock.systemUTC(), Duration.ofMinutes(5));
  }

  private static PersonalDataContributor named(String domain) {
    return new PersonalDataContributor() {
      public String domain() { return domain; }
      public Map<String, Object> export(UUID userId) { return Map.of(); }
      public void erase(UUID userId, UUID requestId) {}
    };
  }

  @Test
  void worksWithoutAnyOtherModuleContribution() {
    UUID id = UUID.randomUUID();
    when(users.findForUpdate(id)).thenReturn(Optional.of(mock(UserAccount.class)));
    when(log.lastOccurrence(any(), any())).thenReturn(Optional.empty());
    var export = service(List.of()).prepare(id);
    assertThat(export.files()).isEmpty();
    assertThat((Map<?, ?>) export.document().get("domains")).isEmpty();
    verify(trail).record(any());
  }

  @Test
  void twoContributorsForTheSameDomainAreRefusedAtStartup() {
    assertThatIllegalStateException()
        .isThrownBy(() -> service(List.of(named("BOOKING"), named("BOOKING"))))
        .withMessageContaining("BOOKING");
  }
}
