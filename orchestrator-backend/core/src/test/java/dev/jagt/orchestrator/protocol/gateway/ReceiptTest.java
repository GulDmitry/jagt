package dev.jagt.orchestrator.protocol.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ReceiptTest {

  @Test
  void acceptedKeepsSequenceZero() {
    assertThat(new Receipt.Accepted(0).sequence()).isZero();
  }

  @Test
  void acceptedRefusesNegativeSequence() {
    assertThatThrownBy(() -> new Receipt.Accepted(-1)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void duplicateRefusesNegativeSequence() {
    assertThatThrownBy(() -> new Receipt.Duplicate(-1))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
