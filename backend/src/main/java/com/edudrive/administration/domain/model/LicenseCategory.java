package com.edudrive.administration.domain.model;

/** Catégorie de permis ; active : proposée par l'école aux nouvelles inscriptions. */
public record LicenseCategory(String code, String label, boolean active) {}
