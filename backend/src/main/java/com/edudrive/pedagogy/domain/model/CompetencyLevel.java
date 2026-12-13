package com.edudrive.pedagogy.domain.model;

public enum CompetencyLevel {

    NOT_ADDRESSED(0, "Non abordée"),
    TO_ACQUIRE(1, "À acquérir"),
    IN_PROGRESS(2, "En cours d'acquisition"),
    ACQUIRED(3, "Acquise"),
    MASTERED(4, "Maîtrisée");

    private final int value;
    private final String label;

    CompetencyLevel(int value, String label) {
        this.value = value;
        this.label = label;
    }

    public int getValue() {
        return value;
    }

    public String getLabel() {
        return label;
    }

    /** Convertit l'entier reçu du client / de la base (0 à 4) en niveau typé. */
    public static CompetencyLevel fromValue(int value) {
        for (CompetencyLevel level : values()) {
            if (level.value == value) {
                return level;
            }
        }
        throw new IllegalArgumentException("Niveau invalide (0 à 4) : " + value);
    }
}