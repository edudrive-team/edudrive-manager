package com.edudrive.booking.domain.model;

import java.util.Objects;
import java.util.UUID;

/** Type de leçon configurable : conduite, circuit, ville, autoroute ou conduite de nuit, par exemple. */
public final class LessonType {
    private final UUID id;
    private final String name;
    private final String licenseCategory;
    private final int durationMinutes;

    /** Crée un type sans imposer de correspondance entre son nom et sa durée. */
    public LessonType(UUID id, String name, String licenseCategory, int durationMinutes) {
        this.id = Objects.requireNonNull(id, "L'identifiant du type est obligatoire.");
        this.name = requireNonBlank(name, "Le nom du type est obligatoire.");
        this.licenseCategory = requireNonBlank(licenseCategory, "La catégorie de permis est obligatoire.");
        if (durationMinutes != 30 && durationMinutes != 60 && durationMinutes != 90) {
            throw new IllegalArgumentException("La durée doit être de 30, 60 ou 90 minutes.");
        }
        this.durationMinutes = durationMinutes;
    }

    private static String requireNonBlank(String value, String message) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getLicenseCategory() {
        return licenseCategory;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }
}
