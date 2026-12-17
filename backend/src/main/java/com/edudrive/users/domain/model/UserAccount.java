package com.edudrive.users.domain.model;

import java.util.UUID;

/** Compte vu par le domaine, indépendant de JPA. */
public record UserAccount(
    UUID id,
    String email,
    String phone,
    String passwordHash,
    String firstName,
    String lastName,
    UserRole role,
    UserStatus status,
    LoginGuard loginGuard,
    long version) {

  /** Le hachage ne doit pas apparaître dans un journal. */
  @Override
  public String toString() {
    return "UserAccount[id=" + id + ", role=" + role + ", status=" + status + "]";
  }
}
