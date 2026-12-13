package com.edudrive.booking.domain.model;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/** Leçon réservée, avec ses horaires et les identifiants des participants et du véhicule. */
public final class Lesson {
    private final UUID id;
    private final LessonType lessonType;
    private final OffsetDateTime startTime;
    private final OffsetDateTime endTime;
    private final LessonStatus status;
    private final UUID studentId;
    private final UUID instructorId;
    private final UUID vehicleId;

    /** Le moniteur et le véhicule peuvent rester non affectés (null) à cette étape. */
    public Lesson(UUID id, LessonType lessonType, OffsetDateTime startTime, OffsetDateTime endTime,
                  LessonStatus status, UUID studentId, UUID instructorId, UUID vehicleId) {
        this.id = Objects.requireNonNull(id, "L'identifiant de la leçon est obligatoire.");
        this.lessonType = Objects.requireNonNull(lessonType, "Le type de leçon est obligatoire.");
        this.startTime = Objects.requireNonNull(startTime, "L'heure de début est obligatoire.");
        this.endTime = Objects.requireNonNull(endTime, "L'heure de fin est obligatoire.");
        this.status = Objects.requireNonNull(status, "Le statut est obligatoire.");
        this.studentId = Objects.requireNonNull(studentId, "L'identifiant de l'élève est obligatoire.");
        this.instructorId = instructorId;
        this.vehicleId = vehicleId;

        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("La fin de la leçon doit être postérieure au début.");
        }
        // Compare la durée exacte, y compris les secondes et les décalages horaires.
        Duration actualDuration = Duration.between(startTime, endTime);
        Duration expectedDuration = Duration.ofMinutes(lessonType.getDurationMinutes());
        if (!actualDuration.equals(expectedDuration)) {
            throw new IllegalArgumentException("Les horaires doivent respecter la durée du type de leçon.");
        }
    }

    public UUID getId() {
        return id;
    }

    public LessonType getLessonType() {
        return lessonType;
    }

    public OffsetDateTime getStartTime() {
        return startTime;
    }

    public OffsetDateTime getEndTime() {
        return endTime;
    }

    public LessonStatus getStatus() {
        return status;
    }

    public UUID getStudentId() {
        return studentId;
    }

    public UUID getInstructorId() {
        return instructorId;
    }

    public UUID getVehicleId() {
        return vehicleId;
    }
}
