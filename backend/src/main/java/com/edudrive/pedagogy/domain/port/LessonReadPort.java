package com.edudrive.pedagogy.domain.port;

public interface LessonReadPort {
    /** La leçon existe-t-elle et lie-t-elle bien ce moniteur à cet élève ? (fourni par M2) */
    boolean lessonBelongsTo(Long lessonId, Long instructorId, Long studentId);

    /** La leçon existe-t-elle et concerne-t-elle cet élève ? (utilisé pour générer le QR côté élève) */
    boolean lessonBelongsToStudent(Long lessonId, Long studentId);
}