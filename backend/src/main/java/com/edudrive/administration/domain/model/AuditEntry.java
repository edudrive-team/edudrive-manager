package com.edudrive.administration.domain.model;

import java.util.Map;
import java.util.UUID;

/**
 * Fait à tracer. La date et l'adresse IP sont ajoutées à l'enregistrement. Ne jamais y mettre de mot
 * de passe, de jeton ou de code.
 *
 * @param actor auteur prouvé, ou null (une connexion refusée ne prouve pas qui l'a tentée)
 */
public record AuditEntry(
    UUID actor,
    String module,
    String action,
    String entityType,
    String entityId,
    Map<String, Object> oldValues,
    Map<String, Object> newValues) {}
