package com.edudrive.planning;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.edudrive.booking.domain.model.BookingException;
import com.edudrive.planning.application.service.ReadinessGateway;
import com.edudrive.planning.domain.port.ExamReadiness;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

class AdvancedProviderTests {
  @Test
  @SuppressWarnings("unchecked")
  void missingM3IsExplicitlyUnavailable() {
    ObjectProvider<ExamReadiness> providers = mock(ObjectProvider.class);
    assertThatThrownBy(() -> new ReadinessGateway(providers).assess(UUID.randomUUID(), "B"))
        .isInstanceOfSatisfying(
            BookingException.class,
            error -> assertThat(error.getKind()).isEqualTo(BookingException.Kind.UNAVAILABLE));
  }

  @Test
  @SuppressWarnings("unchecked")
  void nullM3ResponseNeverAuthorizesExam() {
    ObjectProvider<ExamReadiness> providers = mock(ObjectProvider.class);
    ExamReadiness provider = mock(ExamReadiness.class);
    when(providers.getIfAvailable()).thenReturn(provider);
    assertThatThrownBy(() -> new ReadinessGateway(providers).assess(UUID.randomUUID(), "B"))
        .isInstanceOfSatisfying(
            BookingException.class,
            error -> assertThat(error.getKind()).isEqualTo(BookingException.Kind.UNAVAILABLE));
  }
}
