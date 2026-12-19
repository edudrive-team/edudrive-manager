package com.edudrive.pedagogy.domain.model;

/** Pattern Strategy : une règle = un badge. */
public interface BadgeRule {
    String code();
    boolean isEarned(StudentStats stats);
}