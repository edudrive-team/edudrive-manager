package com.edudrive.users.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.edudrive.users.domain.model.ContactIdentifier.Type;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

class ContactIdentifierTests {
  @ParameterizedTest
  @ValueSource(
      strings = {
        "0612345678", "06 12 34 56 78", "06-12.34 56 78", "+212612345678", "00212 612345678",
        " 0612345678 "
      })
  void everyMoroccanNotationIsTheSamePhone(String raw) {
    assertThat(ContactIdentifier.parse(raw))
        .contains(new ContactIdentifier(Type.PHONE, "+212612345678"));
  }

  @ParameterizedTest
  @CsvSource({"' Sara@Example.TEST ', sara@example.test", "a.b+c@ecole.ac.ma, a.b+c@ecole.ac.ma",
    "anas.b@gmail.com, anas.b@gmail.com", "x@ensmr.ac.ma, x@ensmr.ac.ma", "sara_1@my-school.outlook.com, sara_1@my-school.outlook.com"})
  void emailsAreTrimmedAndLowercased(String raw, String expected) {
    assertThat(ContactIdentifier.parse(raw)).contains(new ContactIdentifier(Type.EMAIL, expected));
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"sara", "sara@", "@x.ma", "a@b", "a b@c.ma", "a@b@c.ma", "12", "+21261234abcd",
    "a@b.c", "anas@gmail", "anas@@gmail.com", "anas @gmail.com", "anas..b@gmail.com", ".anas@gmail.com",
    "anas.@gmail.com", "anas@-gmail.com", "anas@gmail-.com", "anas@gmail..com", "anas@gmail.c0m", "anaé@gmail.com",
    "061234567", "06123456789", "0812345678", "+21261234567", "+2126123456789", "+33612345678", "612345678"})
  void refusesEverythingElse(String raw) {
    assertThat(ContactIdentifier.parse(raw)).isEmpty();
  }

  @Test
  void emailLengthIsLimited() {
    String domain = ("d".repeat(60) + ".").repeat(4);
    assertThat(ContactIdentifier.parse("a".repeat(10 - 4) + "@" + domain + "ma")).isPresent(); // 253
    assertThat(ContactIdentifier.parse("a".repeat(10) + "@" + domain + "ma")).isEmpty(); // 257
    assertThat(ContactIdentifier.parse("a".repeat(65) + "@gmail.com")).isEmpty();
  }

  @ParameterizedTest
  @CsvSource({"+33 6 12 34 56 78, +33612345678", "0033612345678, +33612345678", "0612345678, +212612345678", "Zoé@Exemple.fr, zoé@exemple.fr"})
  void accountsCreatedBeforeTheseRulesAreStillFound(String raw, String expected) {
    assertThat(ContactIdentifier.parseExisting(raw)).map(ContactIdentifier::value).contains(expected);
  }
}
