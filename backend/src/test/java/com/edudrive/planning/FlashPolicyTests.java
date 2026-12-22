package com.edudrive.planning;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.edudrive.booking.application.service.IntegrationGateway;
import com.edudrive.booking.domain.model.BookingException;
import com.edudrive.planning.application.service.*;
import java.util.*;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class FlashPolicyTests {
  @Test
  void disablingShortNoticeExceptionPreventsFlashPublication() {
    var integrations = mock(IntegrationGateway.class);
    var commands = mock(AdvancedCommands.class);
    when(commands.execute(any(), any(), anyString(), any(), any()))
        .thenAnswer(invocation -> ((Supplier<?>) invocation.getArgument(4)).get());
    var service =
        new WaitlistService(
            null,
            integrations,
            null,
            null,
            null,
            null,
            commands,
            null,
            null,
            null,
            "PT10M",
            5,
            false);
    assertThatThrownBy(
            () ->
                service.publish(
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    new WaitlistService.FlashInput(
                        UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), null)))
        .isInstanceOfSatisfying(
            BookingException.class, e -> assertThat(e.getCode()).isEqualTo("FLASH_DISABLED"));
  }

  @Test
  void refusesInvalidCohortConfiguration() {
    assertThatThrownBy(
            () ->
                new WaitlistService(
                    null, null, null, null, null, null, null, null, null, null, "PT10M", 0, true))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
