package com.edudrive.notifications.application.service;

import com.edudrive.notifications.infrastructure.persistence.entity.ReminderEntity;
import com.edudrive.notifications.infrastructure.persistence.repository.ReminderJpaRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.UUID;

/** Programme les rappels par leçon et version, même en présence de plusieurs instances. */
@Service
public class ReminderScheduler {
    private final ReminderJpaRepository reminders;
    private final NotificationDispatcher dispatcher;
    public ReminderScheduler(ReminderJpaRepository reminders, NotificationDispatcher dispatcher) {
        this.reminders = reminders; this.dispatcher = dispatcher;
    }
    private void lock(UUID lessonId) {
        reminders.lockLesson(lessonId.getMostSignificantBits() ^ lessonId.getLeastSignificantBits());
    }
    @Transactional
    public void rescheduleLesson(UUID lessonId, UUID recipientId, Instant newStart, long generation) {
        if (generation < 1) throw new IllegalArgumentException("La version de planning doit être positive");
        lock(lessonId);
        Long latest = reminders.latestGeneration(lessonId);
        if (latest != null && latest > generation) return;
        for (ReminderEntity old : reminders.findByLessonIdAndStatus(lessonId, "PENDING"))
            if (old.getGeneration() < generation) old.cancel();
        Instant now = Instant.now();
        for (int hours : new int[]{8, 1}) {
            Instant sendAt = newStart.minusSeconds(hours * 3600L);
            if (sendAt.isAfter(now))
                reminders.insertIfAbsent(UUID.randomUUID(), lessonId, recipientId, newStart, hours, generation, sendAt);
        }
    }
    @Transactional
    public void cancelLesson(UUID lessonId) {
        lock(lessonId);
        for (ReminderEntity old : reminders.findByLessonIdAndStatus(lessonId, "PENDING")) old.cancel();
    }
    @Scheduled(fixedDelayString="${edudrive.reminders.dispatch-delay-ms:30000}")
    @Transactional
    public void dispatchDue() {
        for (ReminderEntity reminder : reminders.findDue(Instant.now())) {
            String key = "lesson-reminder:" + reminder.getLessonId() + ":" + reminder.getRecipientId()
                + ":" + reminder.getGeneration() + ":" + reminder.getOffsetHours();
            dispatcher.enqueue(reminder.getRecipientId(), "LESSON_REMINDER", "Rappel de leçon",
                "Votre leçon commence à " + reminder.getLessonStartsAt(), key);
            reminder.sent();
        }
    }
}
