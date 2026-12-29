package com.edudrive.notifications;

import com.edudrive.notifications.application.service.NotificationDispatcher;
import com.edudrive.notifications.application.service.ReminderScheduler;
import com.edudrive.notifications.infrastructure.persistence.repository.ReminderJpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class M4ReminderTest {
    @Test void schedulesBothOffsetsForEachRecipientWithAtomicInsert() {
        var repo = mock(ReminderJpaRepository.class);
        when(repo.findByLessonIdAndStatus(any(), any())).thenReturn(List.of());
        var scheduler = new ReminderScheduler(repo, mock(NotificationDispatcher.class));
        var lesson = UUID.randomUUID();
        var student = UUID.randomUUID();
        var instructor = UUID.randomUUID();
        var start = Instant.now().plusSeconds(86400);
        scheduler.rescheduleLesson(lesson, student, start, 1);
        scheduler.rescheduleLesson(lesson, instructor, start, 1);
        verify(repo, times(2)).lockLesson(anyLong());
        for (var recipient : List.of(student, instructor)) {
            verify(repo).insertIfAbsent(any(), eq(lesson), eq(recipient), eq(start), eq(8), eq(1L), eq(start.minusSeconds(8 * 3600)));
            verify(repo).insertIfAbsent(any(), eq(lesson), eq(recipient), eq(start), eq(1), eq(1L), eq(start.minusSeconds(3600)));
        }
        verify(repo, never()).save(any());
    }
    @Test void ignoresStaleGeneration() {
        var repo = mock(ReminderJpaRepository.class);
        var lesson = UUID.randomUUID();
        when(repo.latestGeneration(lesson)).thenReturn(4L);
        new ReminderScheduler(repo, mock(NotificationDispatcher.class))
            .rescheduleLesson(lesson, UUID.randomUUID(), Instant.now().plusSeconds(86400), 3);
        verify(repo, never()).insertIfAbsent(any(), any(), any(), any(), anyInt(), anyLong(), any());
    }
    @Test void rejectsInvalidGeneration() {
        var scheduler = new ReminderScheduler(mock(ReminderJpaRepository.class), mock(NotificationDispatcher.class));
        assertThrows(IllegalArgumentException.class, () ->
            scheduler.rescheduleLesson(UUID.randomUUID(), UUID.randomUUID(), Instant.now(), 0));
    }
}
