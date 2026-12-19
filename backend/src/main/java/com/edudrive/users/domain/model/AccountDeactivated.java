package com.edudrive.users.domain.model;

import java.util.UUID;

/** Publié dans la transaction qui désactive ou verrouille un compte ; auth ferme ses sessions. */
public record AccountDeactivated(UUID userId) {}
