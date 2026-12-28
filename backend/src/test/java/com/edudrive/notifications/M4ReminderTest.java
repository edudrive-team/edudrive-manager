package com.edudrive.notifications;

import com.edudrive.notifications.application.service.NotificationDispatcher;
import com.edudrive.notifications.application.service.ReminderScheduler;
import com.edudrive.notifications.infrastructure.persistence.entity.ReminderEntity;
import com.edudrive.notifications.infrastructure.persistence.repository.ReminderJpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Vérifie la programmation des rappels pour chaque destinataire. */
class M4ReminderTest {
    @Test void schedulesBothOffsetsForEachRecipient() {
        var repo = mock(ReminderJpaRepository.class);
        when(repo.findByLessonIdAndStatus(any(), any())).thenReturn(List.of());
        var scheduler = new ReminderScheduler(repo, mock(NotificationDispatcher.class));
        var lesson = UUID.randomUUID();
        var start = Instant.now().plusSeconds(86400);
        scheduler.rescheduleLesson(lesson, UUID.randomUUID(), start, 1);
        scheduler.rescheduleLesson(lesson, UUID.randomUUID(), start, 1);
        var saved = ArgumentCaptor.forClass(ReminderEntity.class);
        verify(repo, times(4)).save(saved.capture());
        assertEquals(List.of(8, 1, 8, 1), saved.getAllValues().stream().map(ReminderEntity::getOffsetHours).toList());
    }
    @Test void rejectsInvalidGeneration() {
        var scheduler = new ReminderScheduler(mock(ReminderJpaRepository.class), mock(NotificationDispatcher.class));
        assertThrows(IllegalArgumentException.class, () ->
            scheduler.rescheduleLesson(UUID.randomUUID(), UUID.randomUUID(), Instant.now(), 0));
    }
}
