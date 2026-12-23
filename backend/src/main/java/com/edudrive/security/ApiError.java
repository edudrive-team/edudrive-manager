package com.edudrive.security;

import java.util.Map;

/** Même forme JSON que les erreurs de M2 : un seul format à traiter pour le mobile. */
public record ApiError(String code, String message, Map<String, String> fields) {
  public static ApiError of(String code, String message) {
    return new ApiError(code, message, Map.of());
  }
}
