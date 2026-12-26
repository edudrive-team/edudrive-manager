// TrackAdapter.java
package com.edudrive.pedagogy.infrastructure.persistence;

import com.edudrive.pedagogy.domain.model.TrackPoint;
import com.edudrive.pedagogy.domain.port.TrackRepositoryPort;
import com.edudrive.pedagogy.infrastructure.persistence.entity.TrackPointEntity;
import com.edudrive.pedagogy.infrastructure.persistence.repository.TrackJpaRepository;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class TrackAdapter implements TrackRepositoryPort {
    private final TrackJpaRepository repo;
    public TrackAdapter(TrackJpaRepository repo) { this.repo = repo; }

    public void saveAll(UUID lessonId, List<TrackPoint> points) {
        for (TrackPoint p : points) {
            // un renvoi après synchronisation hors-ligne ne crée pas de doublon
            if (repo.existsByLessonIdAndRecordedAt(lessonId, p.recordedAt())) continue;
            TrackPointEntity e = new TrackPointEntity();
            e.lessonId = lessonId;
            e.latitude = p.latitude();
            e.longitude = p.longitude();
            e.recordedAt = p.recordedAt();
            repo.save(e);
        }
    }

    public List<TrackPoint> findByLessonId(UUID lessonId) {
        return repo.findByLessonIdOrderByRecordedAt(lessonId).stream()
                .map(e -> new TrackPoint(e.latitude, e.longitude, e.recordedAt)).toList();
    }
}