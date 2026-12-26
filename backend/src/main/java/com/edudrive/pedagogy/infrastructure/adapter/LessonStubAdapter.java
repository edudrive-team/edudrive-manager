// LessonStubAdapter.java : TEMPORAIRE en attendant M2, actif seulement avec le profil "stub"
package com.edudrive.pedagogy.infrastructure.adapter;

import com.edudrive.pedagogy.domain.model.CompletedLesson;
import com.edudrive.pedagogy.domain.port.*;
import java.time.Instant;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("stub")
public class LessonStubAdapter implements LessonReadPort, LessonLifecyclePort {
    public boolean lessonBelongsTo(UUID l, UUID i, UUID s) { return true; }
    public boolean lessonBelongsToStudent(UUID l, UUID s) { return true; }
    public boolean instructorFollows(UUID i, UUID s) { return true; }
    public List<CompletedLesson> findCompletedLessons(UUID s) { return List.of(); }
    public void start(UUID l, UUID i, Instant at) { }
    public void stop(UUID l, UUID i, Instant at) { }
    public void markAbsent(UUID l, UUID i, Instant at) { }
}