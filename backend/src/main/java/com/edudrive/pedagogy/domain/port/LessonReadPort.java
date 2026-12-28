package com.edudrive.pedagogy.domain.port;

import java.util.UUID;
import com.edudrive.pedagogy.domain.model.CompletedLesson;
import java.util.List;
public interface LessonReadPort {
    /** La leçon existe-t-elle et lie-t-elle bien ce moniteur à cet élève ? (fourni par M2) */
    boolean lessonBelongsTo(UUID lessonId, UUID instructorId, UUID studentId);

    /** La leçon existe-t-elle et concerne-t-elle cet élève ? (utilisé pour générer le QR côté élève) */
    boolean lessonBelongsToStudent(UUID lessonId, UUID studentId);

     List<CompletedLesson> findCompletedLessons(UUID studentId);
     boolean instructorFollows(UUID instructorId, UUID studentId);
}