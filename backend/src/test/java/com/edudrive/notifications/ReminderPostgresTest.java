package com.edudrive.notifications;

import com.edudrive.booking.support.TestDatabaseGuard;
import com.edudrive.notifications.application.service.ReminderScheduler;
import com.edudrive.notifications.infrastructure.persistence.repository.ReminderJpaRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import static org.junit.jupiter.api.Assertions.*;

/** Vérifie les écritures concurrentes sur PostgreSQL et le démarrage des repositories JPA. */
@SpringBootTest(properties = {
    "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}",
    "edudrive.storage.local.root=${java.io.tmpdir}/edudrive-m4-test"
})
@Import(TestDatabaseGuard.class)
class ReminderPostgresTest {
    @Autowired ReminderScheduler scheduler;
    @Autowired ReminderJpaRepository reminders;

    @Test void concurrentRetriesKeepOneReminderPerRecipientAndOffset() throws Exception {
        UUID lesson = UUID.randomUUID(), student = UUID.randomUUID(), instructor = UUID.randomUUID();
        Instant start = Instant.now().plusSeconds(86400);
        var pool = Executors.newFixedThreadPool(8);
        try {
            var tasks = new ArrayList<Callable<Void>>();
            for (int i = 0; i < 16; i++) {
                UUID recipient = i % 2 == 0 ? student : instructor;
                tasks.add(() -> { scheduler.rescheduleLesson(lesson, recipient, start, 1); return null; });
            }
            for (var result : pool.invokeAll(tasks)) result.get();
            assertEquals(4, reminders.findByLessonIdAndStatus(lesson, "PENDING").size());
            scheduler.rescheduleLesson(lesson, student, start.plusSeconds(3600), 2);
            assertEquals(4, reminders.findByLessonIdAndStatus(lesson, "CANCELLED").size());
            assertEquals(2, reminders.findByLessonIdAndStatus(lesson, "PENDING").size());
            scheduler.rescheduleLesson(lesson, instructor, start, 1);
            assertEquals(2, reminders.findByLessonIdAndStatus(lesson, "PENDING").size());
        } finally {
            pool.shutdownNow();
            for (String status : new String[]{"PENDING", "CANCELLED", "SENT"})
                reminders.deleteAll(reminders.findByLessonIdAndStatus(lesson, status));
        }
    }
}
