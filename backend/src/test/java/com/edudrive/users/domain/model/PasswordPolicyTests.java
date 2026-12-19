package com.edudrive.users.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PasswordPolicyTests {
  @ParameterizedTest
  @ValueSource(strings = {"Secret1!", "Été2030?", "Mot de passe 1!"})
  void acceptsStrongPasswords(String password) {
    assertThat(PasswordPolicy.violations(password)).isEmpty();
  }

  @ParameterizedTest
  @CsvSource({
    "Secre1!, 8 caractères minimum",
    "secret1!, une majuscule",
    "Secrets!, un chiffre",
    "Secret12, un caractère spécial",
    "Secret 12, un caractère spécial"
  })
  void namesTheOnlyMissingRule(String password, String rule) {
    assertThat(PasswordPolicy.violations(password)).containsExactly(rule);
  }

  @Test
  void listsEveryMissingRuleAndRefusesWhatBcryptCannotHold() {
    assertThat(PasswordPolicy.violations("abc")).hasSize(4);
    assertThat(PasswordPolicy.violations("A1!" + "a".repeat(69))).isEmpty();
    assertThat(PasswordPolicy.violations("A1!" + "a".repeat(70)))
        .containsExactly("72 octets maximum");
  }
}
