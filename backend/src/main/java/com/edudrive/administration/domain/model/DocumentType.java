package com.edudrive.administration.domain.model;

/** Pièces du dossier élève (cahier §3.3.1). */
public enum DocumentType {
  NATIONAL_ID("CIN", false),
  ID_PHOTO("Photo d'identité", false),
  MEDICAL_CERTIFICATE("Certificat médical", true),
  PROOF_OF_ADDRESS("Justificatif de domicile", false),
  OTHER("Autre", false);

  private final String label;
  private final boolean canExpire;

  DocumentType(String label, boolean canExpire) {
    this.label = label;
    this.canExpire = canExpire;
  }

  public String label() {
    return label;
  }

  /** Une date d'expiration n'a de sens que pour ces pièces. */
  public boolean canExpire() {
    return canExpire;
  }
}
