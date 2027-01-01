package com.edudrive.users.application.service;

import com.edudrive.security.ApiException;
import com.edudrive.users.domain.model.ContactChange;
import com.edudrive.users.domain.model.ContactIdentifier.Type;
import com.edudrive.users.domain.model.ContactIdentifier;
import com.edudrive.users.domain.model.PersonName;
import com.edudrive.users.domain.model.UserAccount;
import java.util.Objects;
import java.util.function.Supplier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.support.TransactionTemplate;

/** Contrôles communs aux écrans de gestion. */
final class AccountRules {
  static final String INVALID_PHONE =
      "Numéro de téléphone invalide : 05, 06 ou 07 suivi de 8 chiffres, ou +212 suivi de 9 chiffres.";

  private AccountRules() {}

  /** Email et téléphone facultatifs, l'un des deux au moins, chacun dans le bon format. */
  static ContactChange contact(String firstName, String lastName, String email, String phone) {
    return contact(firstName, lastName, email, phone, null);
  }

  /**
   * before : compte modifié, ou null. Un contact laissé tel quel est gardé même s'il date d'avant les
   * règles actuelles : sinon plus rien ne serait modifiable sur ce compte.
   */
  static ContactChange contact(
      String firstName, String lastName, String email, String phone, UserAccount before) {
    String normalizedFirstName = name(firstName, "firstName");
    String normalizedLastName = name(lastName, "lastName");
    String normalizedEmail =
        before != null && Objects.equals(email, before.email())
            ? email
            : normalize(email, Type.EMAIL, "INVALID_EMAIL", "email", "Email invalide (exemple : prenom@domaine.com).");
    String normalizedPhone =
        before != null && Objects.equals(phone, before.phone())
            ? phone
            : normalize(phone, Type.PHONE, "INVALID_PHONE", "phone", INVALID_PHONE);
    if (normalizedEmail == null && normalizedPhone == null)
      throw invalid("CONTACT_REQUIRED", "Indiquer un email ou un numéro de téléphone.");
    return new ContactChange(normalizedFirstName, normalizedLastName, normalizedEmail, normalizedPhone);
  }

  static String name(String raw, String field) {
    return PersonName.parse(raw)
        .map(PersonName::value)
        .orElseThrow(
            () ->
                new ApiException(
                    ApiException.Kind.INVALID,
                    "INVALID_NAME",
                    (field.equals("firstName") ? "Prénom" : "Nom")
                        + " invalide : 2 à 50 lettres, avec au besoin une espace, un tiret ou une"
                        + " apostrophe entre deux lettres.",
                    field));
  }

  private static String normalize(String raw, Type type, String code, String field, String message) {
    if (raw == null || raw.isBlank()) return null;
    return ContactIdentifier.parse(raw)
        .filter(c -> c.type() == type)
        .map(ContactIdentifier::value)
        .orElseThrow(() -> new ApiException(ApiException.Kind.INVALID, code, message, field));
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
