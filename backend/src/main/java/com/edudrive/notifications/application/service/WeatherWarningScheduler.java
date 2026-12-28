package com.edudrive.notifications.application.service;

import com.edudrive.booking.domain.model.LessonStatus;
import com.edudrive.booking.domain.port.LessonRepository;
import com.edudrive.fleet.application.port.WeatherPort;
import java.time.*;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Les avertissements automatiques sont activés lorsque la ville de l'école est renseignée. */
@Component
public class WeatherWarningScheduler {
    private final WeatherPort weather;
    private final LessonRepository lessons;
    private final NotificationDispatcher notifications;
    private final String area;
    public WeatherWarningScheduler(WeatherPort weather, LessonRepository lessons,
            NotificationDispatcher notifications, @Value("${edudrive.weather.area:}") String area) {
        this.weather = weather; this.lessons = lessons; this.notifications = notifications; this.area = area;
    }
    /** Recherche les leçons confirmées des prochaines 24 heures en cas de météo défavorable. */
    @Scheduled(fixedDelayString="${edudrive.weather.check-delay-ms:900000}")
    @Transactional
    public void check() {
        // Sans ville configurée, aucune alerte automatique n'est envoyée.
        if (area.isBlank()) return;
        var snapshot = weather.current(area);
        if (snapshot.isEmpty() || !List.of("THUNDERSTORM", "FOG", "SEVERE_PRECIPITATION")
                .contains(snapshot.get().condition())) return;
        var now = OffsetDateTime.now(ZoneOffset.UTC);
        // La fenêtre de trois heures évite de répéter la même alerte à chaque vérification.
        long window = now.toEpochSecond() / 10800;
        for (var lesson : lessons.search(now, now.plusHours(24), null, null, null)) {
            if (lesson.getStatus() != LessonStatus.CONFIRMED) continue;
            for (var recipient : new java.util.HashSet<>(java.util.stream.Stream
                    .of(lesson.getStudentId(), lesson.getInstructorId()).filter(java.util.Objects::nonNull).toList())) {
                notifications.enqueue(recipient, "WEATHER", "Météo défavorable",
                    "Conditions défavorables à " + area + ". Un report sans pénalité peut être demandé.",
                    "weather:" + lesson.getId() + ":" + window + ":" + recipient);
            }
        }
    }
}
