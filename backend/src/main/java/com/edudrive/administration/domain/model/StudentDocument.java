package com.edudrive.administration.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Pièce justificative d'un élève (cahier §3.3.1). Le contenu est dans le stockage de fichiers. */
public record StudentDocument(
    UUID id,
    UUID studentId,
    DocumentType type,
    Status status,
    LocalDate expiresOn,
    StoredFile file,
    UUID uploadedBy,
    Instant uploadedAt,
    UUID reviewedBy,
    Instant reviewedAt,
    String rejectionReason,
    long version) {

  public static final int MAX_VALIDITY_YEARS = 10;

  /** Statuts enregistrés. */
  public enum Status {
    PENDING,
    VALIDATED,
    REJECTED
  }

  /** Statut affiché : EXPIRED est calculé, jamais enregistré, donc jamais périmé. */
  public enum Display {
    PENDING,
    VALIDATED,
    REJECTED,
    EXPIRED
  }

  public Display displayStatus(LocalDate today) {
    if (status == Status.VALIDATED && expiresOn != null && expiresOn.isBefore(today))
      return Display.EXPIRED;
    return Display.valueOf(status.name());
  }

  public static StudentDocument upload(
      UUID studentId, DocumentType type, LocalDate expiresOn, StoredFile file, UUID uploadedBy,
      Instant now, LocalDate today) {
    checkExpiry(type, expiresOn, today);
    return new StudentDocument(
        UUID.randomUUID(), studentId, type, Status.PENDING, expiresOn, file, uploadedBy, now, null,
        null, null, 0);
  }

  /** Validation ; la date d'expiration peut être corrigée à la relecture, sinon elle est gardée. */
  public StudentDocument validate(UUID reviewer, LocalDate correctedExpiry, Instant now, LocalDate today) {
    requirePending();
    LocalDate expiry = correctedExpiry != null ? correctedExpiry : expiresOn;
    checkExpiry(type, expiry, today);
    return new StudentDocument(
        id, studentId, type, Status.VALIDATED, expiry, file, uploadedBy, uploadedAt, reviewer, now,
        null, version);
  }

  public StudentDocument reject(UUID reviewer, String reason, Instant now) {
    requirePending();
    if (reason == null || reason.isBlank())
      throw new DocumentRuleException("REASON_REQUIRED", "Un refus doit être motivé.");
    return new StudentDocument(
        id, studentId, type, Status.REJECTED, expiresOn, file, uploadedBy, uploadedAt, reviewer, now,
        reason.trim(), version);
  }

  private void requirePending() {
    if (status != Status.PENDING)
      throw new DocumentRuleException("DOCUMENT_ALREADY_REVIEWED", "Cette pièce a déjà été relue.");
  }

  private static void checkExpiry(DocumentType type, LocalDate expiresOn, LocalDate today) {
    if (expiresOn == null) return;
    if (!type.canExpire())
      throw new DocumentRuleException(
          "EXPIRY_NOT_ALLOWED", "Seul le certificat médical porte une date d'expiration.");
    if (!expiresOn.isAfter(today))
      throw new DocumentRuleException(
          "DOCUMENT_EXPIRED", "La date d'expiration doit être dans le futur.");
    if (expiresOn.isAfter(today.plusYears(MAX_VALIDITY_YEARS)))
      throw new DocumentRuleException(
          "INVALID_EXPIRY", "Date d'expiration à plus de " + MAX_VALIDITY_YEARS + " ans : à vérifier.");
  }
}
