package dev.jagt.orchestrator.task.observe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class CoverageTest {

  @Test
  void isWholeWhenEveryHeldPartWasSeen() {
    assertThat(new Coverage(3, 3).isWhole()).isTrue();
  }

  @Test
  void isNotWholeWhenPartIsUnseen() {
    assertThat(new Coverage(2, 3).isWhole()).isFalse();
  }

  @Test
  void isNotWholeWhenNoPartWasCounted() {
    assertThat(new Coverage(0, 0).isWhole()).isFalse();
  }

  @Test
  void refusesMoreSeenThanHeld() {
    assertThatThrownBy(() -> new Coverage(4, 3)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void refusesNegativeSeenCount() {
    assertThatThrownBy(() -> new Coverage(-1, 3)).isInstanceOf(IllegalArgumentException.class);
  }
}
