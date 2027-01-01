package com.edudrive.users.domain.port;

import com.edudrive.users.domain.model.LoginGuard;
import com.edudrive.users.domain.model.UserAccount;
import java.util.Optional;
import java.util.UUID;

/** Accès aux comptes pour les autres modules de M1. */
public interface UserAccounts {
  Optional<UserAccount> findById(UUID id);

  /** Email (sans tenir compte de la casse) ou numéro de téléphone. */
  Optional<UserAccount> findByIdentifier(String identifier);

  /** Vrai si ce moniteur est habilité pour cette catégorie de permis. */
  boolean teaches(UUID instructorId, String licenseCategory);

  /** Verrouille la ligne jusqu'à la fin de la transaction. */
  Optional<UserAccount> findForUpdate(UUID id);

  /** Échoue avec DataIntegrityViolationException si l'email ou le téléphone est déjà pris. */
  void create(UserAccount account);

  /** Sans effet si le compte n'est plus PENDING. */
  void updatePending(UUID id, String passwordHash, String firstName, String lastName);

  /** Vrai si l'école a envoyé une invitation pour ce compte. */
  boolean invited(UUID id);

  /** Faux si le titulaire se connecte avec Google et n'a jamais choisi de mot de passe. */
  boolean hasPassword(UUID id);

  /** Le mot de passe enregistré n'est connu de personne ; {@link #updatePassword} en définit un vrai. */
  void forgetPassword(UUID id);

  /** PENDING vers ACTIVE uniquement ; le contact est désormais confirmé. */
  void activate(UUID id);

  /** Supprime une inscription jamais activée ; sans effet si le compte n'est plus PENDING. */
  void deletePending(UUID id);

  void updatePassword(UUID id, String passwordHash);

  void saveLoginGuard(UUID id, LoginGuard guard);
}
