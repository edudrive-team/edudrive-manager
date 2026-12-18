package com.edudrive.administration.domain.model;

/** Fichier refusé à l'entrée : vide, trop gros ou d'un type non accepté. */
public class FileRejectedException extends RuntimeException {
  private final String code;

  public FileRejectedException(String code, String message) {
    super(message);
    this.code = code;
  }

  public String getCode() {
    return code;
  }
}
