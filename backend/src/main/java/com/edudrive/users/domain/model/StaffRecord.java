package com.edudrive.users.domain.model;

import java.util.SortedSet;

/** Membre du personnel et, pour un moniteur, les catégories qu'il enseigne. */
public record StaffRecord(
    UserAccount account, SortedSet<String> categories, ContactState contacts) {}
