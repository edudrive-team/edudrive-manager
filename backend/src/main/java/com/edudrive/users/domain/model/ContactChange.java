package com.edudrive.users.domain.model;

/** Nouvelles coordonnées d'un compte ; email et phone déjà normalisés, l'un des deux au moins. */
public record ContactChange(String firstName, String lastName, String email, String phone) {}
