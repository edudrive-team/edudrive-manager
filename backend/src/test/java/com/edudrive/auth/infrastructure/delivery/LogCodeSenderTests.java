package com.edudrive.auth.infrastructure.delivery;

import static org.assertj.core.api.Assertions.assertThat;

import com.edudrive.auth.domain.port.CodeSender;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class LogCodeSenderTests {
  private final ApplicationContextRunner context =
      new ApplicationContextRunner().withUserConfiguration(LogCodeSender.class);

  @Test
  void isAbsentByDefault() {
    context.run(c -> assertThat(c).doesNotHaveBean(CodeSender.class));
    context
        .withPropertyValues("edudrive.security.code.log-delivery=false")
        .run(c -> assertThat(c).doesNotHaveBean(CodeSender.class));
  }

  @Test
  void isEnabledByProperty() {
    context
        .withPropertyValues("edudrive.security.code.log-delivery=true")
        .run(c -> assertThat(c).hasSingleBean(CodeSender.class));
  }
}
