package com.edudrive.users.domain.model;

import java.time.Instant;

/** Photo de profil : clé opaque dans le stockage de fichiers, jamais une URL. */
public record ProfilePhoto(String storageKey, String contentType, Instant updatedAt) {}
