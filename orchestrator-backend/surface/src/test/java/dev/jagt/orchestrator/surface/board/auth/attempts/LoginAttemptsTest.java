package dev.jagt.orchestrator.surface.board.auth.attempts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class LoginAttemptsTest {

  private static final String PEER_ONE = "peer-one.example";
  private static final String PEER_TWO = "peer-two.example";
  private static final String PEER_THREE = "peer-three.example";

  private final Clock clock = mock(Clock.class);
  private final LoginAttempts attempts =
      new LoginAttempts(new LoginBackoff(3, Duration.ofMinutes(5), 2), clock);

  @Test
  void refusesPeerForTheBackoffOnceItFailedTheLimit() {
    when(clock.millis()).thenReturn(1_000L);

    attempts.failed(PEER_ONE);
    attempts.failed(PEER_ONE);
    attempts.failed(PEER_ONE);

    assertThat(attempts.remaining(PEER_ONE)).isEqualTo(Duration.ofMinutes(5));
  }

  @Test
  void letsPeerTryBelowTheLimit() {
    when(clock.millis()).thenReturn(1_000L);

    attempts.failed(PEER_ONE);
    attempts.failed(PEER_ONE);

    assertThat(attempts.remaining(PEER_ONE)).isZero();
  }

  @Test
  void leavesAnotherPeerUntouched() {
    when(clock.millis()).thenReturn(1_000L);

    attempts.failed(PEER_ONE);
    attempts.failed(PEER_ONE);
    attempts.failed(PEER_ONE);

    assertThat(attempts.remaining(PEER_TWO)).isZero();
  }

  @Test
  void forgetsFailuresWhenThePeerLogsIn() {
    when(clock.millis()).thenReturn(1_000L);
    attempts.failed(PEER_ONE);
    attempts.failed(PEER_ONE);

    attempts.succeeded(PEER_ONE);
    attempts.failed(PEER_ONE);
    attempts.failed(PEER_ONE);

    assertThat(attempts.remaining(PEER_ONE)).isZero();
  }

  @Test
  void letsPeerTryAgainWhenTheBackoffHasPassed() {
    when(clock.millis()).thenReturn(1_000L);
    attempts.failed(PEER_ONE);
    attempts.failed(PEER_ONE);
    attempts.failed(PEER_ONE);

    when(clock.millis()).thenReturn(1_000L + 300_000L);

    assertThat(attempts.remaining(PEER_ONE)).isZero();
  }

  @Test
  void countsFromOneAgainWhenTheLastFailureIsOlderThanTheBackoff() {
    when(clock.millis()).thenReturn(1_000L);
    attempts.failed(PEER_ONE);
    attempts.failed(PEER_ONE);

    when(clock.millis()).thenReturn(1_000L + 300_000L);
    attempts.failed(PEER_ONE);

    assertThat(attempts.remaining(PEER_ONE)).isZero();
  }

  @Test
  void dropsTheLeastRecentlySeenPeerPastTheCap() {
    when(clock.millis()).thenReturn(1_000L);
    attempts.failed(PEER_ONE);
    attempts.failed(PEER_ONE);
    attempts.failed(PEER_ONE);

    attempts.failed(PEER_TWO);
    attempts.failed(PEER_THREE);

    assertThat(attempts.remaining(PEER_ONE)).isZero();
  }
}
