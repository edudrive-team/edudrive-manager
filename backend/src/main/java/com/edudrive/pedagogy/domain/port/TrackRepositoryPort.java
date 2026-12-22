package com.edudrive.pedagogy.domain.port;

import com.edudrive.pedagogy.domain.model.TrackPoint;
import java.util.List;

public interface TrackRepositoryPort {
    void saveAll(Long lessonId, List<TrackPoint> points);
    List<TrackPoint> findByLessonId(Long lessonId);    // trié par date
}