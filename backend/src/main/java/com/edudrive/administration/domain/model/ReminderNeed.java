package com.edudrive.administration.domain.model;

import java.util.UUID;

/**
 * Situation à relancer aujourd'hui pour un élève.
 *
 * @param subject ce qui est concerné (par exemple le forfait) : s'il change, les étapes repartent de J
 */
public record ReminderNeed(UUID studentId, ReminderKind kind, String subject, String title, String body) {}
