package com.edudrive.notifications.application.service;

import com.edudrive.booking.domain.model.LessonStatus;
import com.edudrive.booking.domain.port.LessonEvents;
import com.edudrive.booking.domain.port.LessonRepository;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Consomme les faits durables M2 et programme les rappels sur la version courante. */
@Component
public class BookingNotificationRelay {
    private final ObjectProvider<LessonEvents> events;
    private final LessonRepository lessons;
    private final NotificationDispatcher dispatcher;
    private final ReminderScheduler reminders;
    public BookingNotificationRelay(ObjectProvider<LessonEvents> events, LessonRepository lessons,
            NotificationDispatcher dispatcher, ReminderScheduler reminders) {
        this.events = events; this.lessons = lessons; this.dispatcher = dispatcher; this.reminders = reminders;
    }
    /** Ignore les versions périmées pour la programmation et acquitte chaque événement après traitement. */
    @Scheduled(fixedDelayString = "${edudrive.notifications.booking-delay-ms:5000}")
    @Transactional
    public void consume() {
        var source = events.getIfAvailable();
        if (source == null) return;
        for (var event : source.pendingEvents(100)) {
            var lesson = lessons.find(event.lessonId()).orElseThrow();
            // Une ancienne version ne doit pas remplacer les rappels du planning actuel.
            if (lesson.getVersion() == event.version()) {
                boolean active = lesson.getStatus() == LessonStatus.CONFIRMED;
                if (active) {
                    reminders.rescheduleLesson(lesson.getId(), lesson.getStudentId(),
                            lesson.getStartTime().toInstant(), Math.max(1, lesson.getVersion()));
                    if (lesson.getInstructorId() != null)
                        reminders.rescheduleLesson(lesson.getId(), lesson.getInstructorId(),
                                lesson.getStartTime().toInstant(), Math.max(1, lesson.getVersion()));
                } else if (lesson.getStatus() != LessonStatus.SCHEDULED) {
                    reminders.cancelLesson(lesson.getId());
                }
            }
            if (event.type().equals("LessonCancelled") || event.type().equals("LessonRescheduled")
                    || event.type().equals("VehicleUnavailableAffectsLesson")) {
                notify(event.id(), lesson.getStudentId(), event.type());
                if (lesson.getInstructorId() != null) notify(event.id(), lesson.getInstructorId(), event.type());
            }
            // L'acquittement intervient après le traitement de l'événement.
            source.acknowledge(event.id());
        }
    }
    private void notify(UUID event, UUID recipient, String type) {
        dispatcher.enqueue(recipient, type, "Mise à jour de leçon",
                "Une modification de votre leçon est disponible dans le planning.",
                "booking:" + event + ":" + recipient);
    }
}
