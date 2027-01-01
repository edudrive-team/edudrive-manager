package com.edudrive.users.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

class PersonNameTests {
  @ParameterizedTest
  @ValueSource(strings = {"Aït-Ben Haddou", "O'Neil", "محمد", "عبد الرحمن", "مُحَمَّد", "Li", "Éloïse"})
  void acceptsLettersOfAnyScript(String name) {
    assertThat(PersonName.parse(name)).contains(new PersonName(name));
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(
      strings = {
        "Anas2", "@@", "A", " ", "Sara😀", "-Ali", "Ali-", "El--Idrissi", "Ali '", "M. Ali", "Ali_B",
        "٣٤", "<b>Ali</b>"
      })
  void refusesEverythingElse(String name) {
    assertThat(PersonName.parse(name)).isEmpty();
  }

  @Test
  void extraSpacesAndTypographicApostropheAreCleaned() {
    assertThat(PersonName.parse("  El   Idrissi ")).contains(new PersonName("El Idrissi"));
    assertThat(PersonName.parse("O’Neil")).contains(new PersonName("O'Neil"));
    // « é » en deux caractères (e + accent) : enregistré en un seul.
    assertThat(PersonName.parse("Zoe\u0301")).contains(new PersonName("Zo\u00e9"));
  }

  @Test
  void lengthIsLimited() {
    assertThat(PersonName.parse("a".repeat(50))).isPresent();
    assertThat(PersonName.parse("a".repeat(51))).isEmpty();
  }
}
