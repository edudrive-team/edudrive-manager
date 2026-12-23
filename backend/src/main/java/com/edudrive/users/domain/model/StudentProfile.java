package com.edudrive.users.domain.model;

import java.util.UUID;

/** Formation de l'élève : catégorie visée, moniteur référent et état du dossier. */
public record StudentProfile(
    UUID userId, String licenseCategory, UUID referentInstructorId, StudentStatus status) {}
