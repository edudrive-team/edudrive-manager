package com.edudrive.users.domain.model;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Droits de l'administration (cahier §3.4.1), accordés aux rôles dans role_permissions et vérifiés par
 * SecurityConfig. Un droit de modification permet aussi la lecture correspondante.
 */
public enum Permission {
  /** Élèves et dossiers : consulter, télécharger une pièce. */
  STUDENT_READ,
  /** Élèves et dossiers : inscrire, modifier, référent, pièces. */
  STUDENT_MANAGE,
  /** Forfaits des élèves et catalogue : consulter. */
  PACKAGE_READ,
  /** Forfaits des élèves : attribuer, ajuster, prolonger. */
  PACKAGE_ADJUST,
  /** Catalogue des offres. */
  OFFER_MANAGE,
  /** Annuaire du personnel. */
  STAFF_READ,
  /** Personnel : créer, modifier, catégories enseignées. */
  STAFF_MANAGE,
  /** Activer, désactiver ou verrouiller un compte. */
  ACCOUNT_MANAGE,
  /** Configuration de l'école : consulter. */
  SETTINGS_READ,
  /** Configuration de l'école et catégories de permis : modifier. */
  SETTINGS_EDIT,
  /** Journal d'audit. */
  AUDIT_READ,
  /** Demandes d'effacement (RGPD). */
  ERASURE_MANAGE;

  private static final Set<Permission> ADMIN_ALWAYS =
      Collections.unmodifiableSet(EnumSet.of(STAFF_MANAGE, SETTINGS_EDIT));

  /** Droits qu'on ne peut pas retirer à ce rôle : l'école garde toujours quelqu'un pour la gérer. */
  public static Set<Permission> lockedFor(UserRole role) {
    return role == UserRole.ADMIN ? ADMIN_ALWAYS : Set.of();
  }
}
