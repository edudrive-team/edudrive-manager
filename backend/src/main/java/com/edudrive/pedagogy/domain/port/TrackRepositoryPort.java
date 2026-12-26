package com.edudrive.pedagogy.domain.port;

import java.util.UUID;

import com.edudrive.pedagogy.domain.model.TrackPoint;
import java.util.List;

public interface TrackRepositoryPort {
    void saveAll(UUID lessonId, List<TrackPoint> points);
    List<TrackPoint> findByLessonId(UUID lessonId);    // trié par date
}