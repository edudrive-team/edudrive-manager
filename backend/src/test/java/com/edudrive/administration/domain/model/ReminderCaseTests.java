package com.edudrive.administration.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.edudrive.administration.domain.model.ReminderCase.Channel;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ReminderCaseTests {
  private static final LocalDate J = LocalDate.of(2027, 1, 4);

  /** Calendrier J, J+3, J+7 ; -1 : rien à envoyer. */
  @ParameterizedTest
  @CsvSource({
    "0,,0", "0,0,-1", "2,0,-1", "3,0,1", "3,1,-1", "6,1,-1", "7,1,2", "30,2,-1",
    "7,0,2", // serveur arrêté à J+3 : une seule relance, la plus récente
    "5,,1"
  })
  void stepDue(int daysAfter, Integer lastStep, int expected) {
    var due = new ReminderCase(UUID.randomUUID(), J, lastStep).stepDue(List.of(0, 3, 7), J.plusDays(daysAfter));
    assertThat(due.orElse(-1)).isEqualTo(expected);
  }

  @Test
  void theFirstStepCanWait() {
    var opened = new ReminderCase(UUID.randomUUID(), J, null);
    assertThat(opened.stepDue(List.of(2), J.plusDays(1))).isEmpty();
    assertThat(opened.stepDue(List.of(2), J.plusDays(2))).hasValue(0);
  }

  @Test
  void pushFirstThenEmail() {
    assertThat(List.of(0, 1, 2).stream().map(ReminderCase::channelOf))
        .containsExactly(Channel.PUSH, Channel.EMAIL, Channel.EMAIL);
  }
}
