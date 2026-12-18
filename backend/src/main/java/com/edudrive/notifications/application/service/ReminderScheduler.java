package com.edudrive.notifications.application.service;

import com.edudrive.notifications.infrastructure.persistence.entity.ReminderEntity;
import com.edudrive.notifications.infrastructure.persistence.repository.ReminderJpaRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.UUID;

/**
 * REST adapter for the notifications module. It translates HTTP input into application calls and serializes responses.
 */
@Service
public class ReminderScheduler {
    private final ReminderJpaRepository reminders;
    private final NotificationDispatcher dispatcher;
    public ReminderScheduler(ReminderJpaRepository reminders,NotificationDispatcher dispatcher){this.reminders=reminders;this.dispatcher=dispatcher;}

    /** Called by M2 after a lesson creation or reschedule; version makes replay idempotent. */
    /** Cancels pending reminders from the prior schedule generation and creates future H-8/H-1 reminders. */
    @Transactional
    public void rescheduleLesson(UUID lessonId,UUID recipientId,Instant newStart,long generation){
        if(generation<1)throw new IllegalArgumentException("La version de planning doit être positive");
        if(reminders.existsByLessonIdAndGeneration(lessonId,generation))return;
        for(ReminderEntity old:reminders.findByLessonIdAndStatus(lessonId,"PENDING"))old.cancel();
        for(int hours:new int[]{8,1}){
            Instant sendAt=newStart.minusSeconds(hours*3600L);
            if(sendAt.isAfter(Instant.now())) reminders.save(new ReminderEntity(lessonId,recipientId,newStart,hours,generation));
        }
    }

    @Scheduled(fixedDelayString="${edudrive.reminders.dispatch-delay-ms:30000}")
    /** Turns due reminders into idempotent notifications and marks the reminders as sent. */
    @Transactional
    public void dispatchDue(){
        for(ReminderEntity reminder:reminders.findDue(Instant.now())){
            String key="lesson-reminder:"+reminder.getLessonId()+":"+reminder.getGeneration()+":"+reminder.getOffsetHours();
            dispatcher.enqueue(reminder.getRecipientId(),"LESSON_REMINDER",
                    "Rappel de leçon", "Votre leçon commence à " + reminder.getLessonStartsAt(), key);
            reminder.sent();
        }
    }
}
