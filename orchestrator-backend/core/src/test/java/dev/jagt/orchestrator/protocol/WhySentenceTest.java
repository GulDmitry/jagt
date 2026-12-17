package dev.jagt.orchestrator.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class WhySentenceTest {

  @Test
  void acceptsReasonOfExactlyTheLongestAllowedLength() {
    assertThat(WhySentence.violation("x".repeat(120))).isEmpty();
  }

  @Test
  void refusesReasonOneCharacterPastTheLimit() {
    assertThat(WhySentence.violation("x".repeat(121))).isPresent();
  }

  @Test
  void refusesMissingReason() {
    assertThat(WhySentence.violation(null)).isPresent();
  }
}
