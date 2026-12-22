package com.edudrive.administration.domain.model;

/**
 * Fichier accepté et rangé. storageKey est opaque (UUID) : ce n'est ni un chemin ni une URL, et
 * seul l'API, après contrôle des droits, peut relire le contenu.
 */
public record StoredFile(
    String storageKey, FileType type, long sizeBytes, String sha256, String originalName) {}
