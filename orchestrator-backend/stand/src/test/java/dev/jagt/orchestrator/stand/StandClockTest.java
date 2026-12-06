package dev.jagt.orchestrator.stand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class StandClockTest {

  @Test
  void readsTheMachinesClockNotFrozenOne() {
    Instant before = Instant.now(Clock.systemUTC());

    Instant read = StandClock.now();

    assertThat(read).isBetween(before, Instant.now(Clock.systemUTC()));
  }

  @Test
  void pauseAnInterruptedThreadCannotKeepIsFailureThatKeepsTheInterrupt() {
    Thread.currentThread().interrupt();

    assertThatThrownBy(() -> StandClock.pause(Duration.ofMillis(1)))
        .isInstanceOf(StandFailure.class);
    assertThat(Thread.interrupted()).isTrue();
  }

  @Test
  void shortPauseReturns() {
    StandClock.pause(Duration.ZERO);

    assertThat(Thread.currentThread().isInterrupted()).isFalse();
  }
}
