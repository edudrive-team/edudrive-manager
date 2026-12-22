package com.edudrive.notifications.application.service;

import com.edudrive.notifications.infrastructure.persistence.entity.ReminderEntity;
import com.edudrive.notifications.infrastructure.persistence.repository.ReminderJpaRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.UUID;

/** Programme les rappels avant une leçon et annule les anciennes échéances après modification. */
@Service
public class ReminderScheduler {
    private final ReminderJpaRepository reminders;
    private final NotificationDispatcher dispatcher;
    public ReminderScheduler(ReminderJpaRepository reminders,NotificationDispatcher dispatcher){this.reminders=reminders;this.dispatcher=dispatcher;}

    /** M2 fournit la version du planning après création ou report pour éviter les doublons de rappels. */
    @Transactional
    public void rescheduleLesson(UUID lessonId,UUID recipientId,Instant newStart,long generation){
        if(generation<1)throw new IllegalArgumentException("La version de planning doit être positive");
        // Une version déjà programmée ne crée pas de nouveaux rappels.
        if(reminders.existsByLessonIdAndRecipientIdAndGeneration(lessonId,recipientId,generation))return;
        // Les anciens rappels sont annulés lorsque la version change.
        for(ReminderEntity old:reminders.findByLessonIdAndStatus(lessonId,"PENDING"))
            if(old.getGeneration()!=generation)old.cancel();
        // Les deux échéances sont calculées à partir de l'heure de début.
        for(int hours:new int[]{8,1}){
            Instant sendAt=newStart.minusSeconds(hours*3600L);
            if(sendAt.isAfter(Instant.now())) reminders.save(new ReminderEntity(lessonId,recipientId,newStart,hours,generation));
        }
    }

    /** Annule les rappels encore en attente pour cette leçon. */
    @Transactional
    public void cancelLesson(UUID lessonId) {
        for (ReminderEntity old : reminders.findByLessonIdAndStatus(lessonId,"PENDING")) old.cancel();
    }

    /** Transforme les rappels arrivés à échéance en notifications. */
    @Scheduled(fixedDelayString="${edudrive.reminders.dispatch-delay-ms:30000}")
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
