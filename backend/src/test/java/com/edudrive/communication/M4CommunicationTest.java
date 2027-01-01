package com.edudrive.communication;

import com.edudrive.communication.application.service.CommunicationService;
import com.edudrive.communication.infrastructure.persistence.entity.MessageEntity;
import com.edudrive.communication.infrastructure.persistence.repository.AlertJpaRepository;
import com.edudrive.communication.infrastructure.persistence.repository.FeedbackJpaRepository;
import com.edudrive.communication.infrastructure.persistence.repository.MessageJpaRepository;
import com.edudrive.communication.web.dto.MessageRequest;
import com.edudrive.communication.web.dto.AlertRequest;
import com.edudrive.fleet.application.port.WeatherPort;
import com.edudrive.notifications.application.service.NotificationDispatcher;
import com.edudrive.notifications.application.service.StaffNotificationService;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Vérifie la création d'un message et la notification associée. */
class M4CommunicationTest {
    @Test void studentReportIsForwardedToSecretary() {
        var alerts = mock(AlertJpaRepository.class);
        var staff = mock(StaffNotificationService.class);
        var service = new CommunicationService(mock(MessageJpaRepository.class), mock(FeedbackJpaRepository.class),
            alerts, mock(NotificationDispatcher.class), mock(WeatherPort.class), staff);
        when(alerts.save(any())).thenAnswer(call -> call.getArgument(0));
        var report = service.createAlert(UUID.randomUUID(), new AlertRequest("REPORT", null, "Retard", null, null));
        assertEquals("OPEN", report.getStatus());
        verify(staff).supervisors(eq("REPORT"), anyString(), eq("Retard"), anyString(), eq(false));
        report.resolve();
        assertEquals("RESOLVED", report.getStatus());
    }
    @Test void messageIsStoredAndRecipientIsNotified() {
        var messages = mock(MessageJpaRepository.class);
        var notifications = mock(NotificationDispatcher.class);
        var service = new CommunicationService(messages, mock(FeedbackJpaRepository.class),
            mock(AlertJpaRepository.class), notifications, mock(WeatherPort.class), mock(StaffNotificationService.class));
        var sender = UUID.randomUUID();
        var recipient = UUID.randomUUID();
        var lesson = UUID.randomUUID();
        when(messages.save(any(MessageEntity.class))).thenAnswer(call -> call.getArgument(0));
        var message = service.sendMessage(sender, "LESSON", lesson, new MessageRequest(recipient, " Bonjour "), "test-1");
        assertEquals("Bonjour", message.getBody());
        assertEquals(recipient, message.getRecipientId());
        verify(notifications).enqueue(recipient, "MESSAGE", "Nouveau message", "Bonjour", "message:test-1");
    }

    @Test void adverseWeatherNotifiesEachRecipientOnce() {
        var weather = mock(WeatherPort.class);
        var notifications = mock(NotificationDispatcher.class);
        var service = new CommunicationService(mock(MessageJpaRepository.class), mock(FeedbackJpaRepository.class),
            mock(AlertJpaRepository.class), notifications, weather, mock(StaffNotificationService.class));
        when(weather.current("Casablanca")).thenReturn(Optional.of(
            new WeatherPort.WeatherSnapshot("Casablanca", "FOG", 14, Instant.now())));
        var recipient = UUID.randomUUID();
        service.weatherWarning("Casablanca", java.util.List.of(recipient, recipient), UUID.randomUUID());
        verify(notifications, times(1)).enqueue(eq(recipient), eq("WEATHER"), anyString(), anyString(), anyString());
    }
}
