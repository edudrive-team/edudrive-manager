package com.edudrive.users.application.service;

import com.edudrive.security.ApiException;
import com.edudrive.users.domain.model.ContactChange;
import com.edudrive.users.domain.model.ContactIdentifier;
import com.edudrive.users.domain.model.ContactIdentifier.Type;
import java.util.function.Supplier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.support.TransactionTemplate;

/** Contrôles communs aux écrans de gestion. */
final class AccountRules {
  private AccountRules() {}

  /** Email et téléphone facultatifs, l'un des deux au moins, chacun dans le bon format. */
  static ContactChange contact(String firstName, String lastName, String email, String phone) {
    String normalizedEmail = normalize(email, Type.EMAIL, "INVALID_EMAIL", "Email invalide.");
    String normalizedPhone =
        normalize(phone, Type.PHONE, "INVALID_PHONE", "Numéro de téléphone invalide.");
    if (normalizedEmail == null && normalizedPhone == null)
      throw invalid("CONTACT_REQUIRED", "Indiquer un email ou un numéro de téléphone.");
    return new ContactChange(firstName.trim(), lastName.trim(), normalizedEmail, normalizedPhone);
  }

  private static String normalize(String raw, Type type, String code, String message) {
    if (raw == null || raw.isBlank()) return null;
    return ContactIdentifier.parse(raw)
        .filter(c -> c.type() == type)
        .map(ContactIdentifier::value)
        .orElseThrow(() -> invalid(code, message));
  }

  /** Un email ou un téléphone déjà utilisé : 409 plutôt qu'une erreur 500. */
  static <T> T saving(TransactionTemplate transaction, Supplier<T> work) {
    try {
      return transaction.execute(t -> work.get());
    } catch (DataIntegrityViolationException duplicate) {
      throw new ApiException(
          ApiException.Kind.CONFLICT,
          "CONTACT_ALREADY_USED",
          "Cet email ou ce numéro est déjà utilisé par un autre compte.");
    }
  }

  static ApiException invalid(String code, String message) {
    return new ApiException(ApiException.Kind.INVALID, code, message);
  }

  static ApiException notFound(String what) {
    return new ApiException(ApiException.Kind.NOT_FOUND, "NOT_FOUND", what + " introuvable.");
  }

  static ApiException stale() {
    return new ApiException(
        ApiException.Kind.CONFLICT,
        "STALE_VERSION",
        "Le compte a été modifié entre-temps : recharger puis recommencer.");
  }
}
