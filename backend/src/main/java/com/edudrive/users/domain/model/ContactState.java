package com.edudrive.users.domain.model;

import com.edudrive.users.domain.model.ContactIdentifier.Type;
import java.time.Instant;

/**
 * Vérification des contacts d'un compte.
 *
 * @param pendingEmail nouvel email pas encore confirmé, ou null
 * @param pendingPhone nouveau téléphone pas encore confirmé, ou null
 * @param invitedAt dernière invitation envoyée par l'école, ou null
 * @param unverified aucun contact n'a jamais été confirmé
 */
public record ContactState(
    String pendingEmail, String pendingPhone, Instant invitedAt, boolean unverified) {
  public static final ContactState NONE = new ContactState(null, null, null, false);

  public String pending(Type type) {
    return type == Type.EMAIL ? pendingEmail : pendingPhone;
  }
}
