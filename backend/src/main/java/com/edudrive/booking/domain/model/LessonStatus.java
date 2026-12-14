package com.edudrive.booking.domain.model;

/** Les sept états possibles d'une leçon de conduite. */
public enum LessonStatus {
    // Demande déposée, en attente de planification.
    REQUESTED,
    // Leçon placée dans le planning.
    SCHEDULED,
    // Réservation confirmée.
    CONFIRMED,
    // Leçon en cours de réalisation.
    IN_PROGRESS,
    // Leçon terminée.
    COMPLETED,
    // Leçon annulée.
    CANCELLED,
    // Absence de l'élève enregistrée pour la leçon.
    ABSENT
}
