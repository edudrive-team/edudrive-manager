package com.edudrive.users.domain.model;

/** Compte et dossier de formation d'un élève. */
public record StudentRecord(UserAccount account, StudentProfile profile, ContactState contacts) {}
