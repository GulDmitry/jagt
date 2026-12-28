package dev.jagt.orchestrator.protocol.read;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class RoundReadFailureTest {

  @Test
  @Tag("scenario:protocol/a-word-outside-the-vocabulary")
  void aNamedFailureIsKeptAsWritten() {
    assertThat(RoundRead.failureOf("git show was refused")).isEqualTo("git show was refused");
  }

  @Test
  @Tag("scenario:protocol/a-word-outside-the-vocabulary")
  void aFailureOfNoneIsBlank() {
    assertThat(RoundRead.failureOf("none")).isEmpty();
  }
}
