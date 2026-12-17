package com.edudrive.auth.application.service;

import com.edudrive.users.domain.model.UserAccount;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Même durée de calcul que le compte existe ou non, pour ne pas révéler qui est inscrit. */
@Component
public class PasswordVerifier {
  private final PasswordEncoder passwords;
  private final String unknownUserHash;

  public PasswordVerifier(PasswordEncoder passwords) {
    this.passwords = passwords;
    this.unknownUserHash = passwords.encode(UUID.randomUUID().toString());
  }

  boolean matches(String password, Optional<UserAccount> user) {
    boolean valid =
        passwords.matches(password, user.map(UserAccount::passwordHash).orElse(unknownUserHash));
    return valid && user.isPresent();
  }
}
