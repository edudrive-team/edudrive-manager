package com.edudrive.users.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.edudrive.users.domain.model.ContactIdentifier.Type;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

class ContactIdentifierTests {
  @ParameterizedTest
  @ValueSource(
      strings = {
        "0612345678", "06 12 34 56 78", "06-12.34 56 78", "+212612345678", "00212 612345678"
      })
  void everyMoroccanNotationIsTheSamePhone(String raw) {
    assertThat(ContactIdentifier.parse(raw))
        .contains(new ContactIdentifier(Type.PHONE, "+212612345678"));
  }

  @ParameterizedTest
  @CsvSource({"' Sara@Example.TEST ', sara@example.test", "a.b+c@ecole.ac.ma, a.b+c@ecole.ac.ma"})
  void emailsAreTrimmedAndLowercased(String raw, String expected) {
    assertThat(ContactIdentifier.parse(raw)).contains(new ContactIdentifier(Type.EMAIL, expected));
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"sara", "sara@", "@x.ma", "a@b", "a b@c.ma", "a@b@c.ma", "12", "+21261234abcd"})
  void refusesEverythingElse(String raw) {
    assertThat(ContactIdentifier.parse(raw)).isEmpty();
  }
}
