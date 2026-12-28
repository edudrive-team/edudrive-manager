package com.edudrive.pedagogy.infrastructure.persistence.repository;

import com.edudrive.pedagogy.infrastructure.persistence.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.*;

public interface TrackJpaRepository extends JpaRepository<TrackPointEntity, Long> {

    boolean existsByLessonIdAndRecordedAt(UUID lessonId, Instant recordedAt);

    List<TrackPointEntity> findByLessonIdOrderByRecordedAt(UUID lessonId);
}