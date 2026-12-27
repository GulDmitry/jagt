package dev.jagt.orchestrator.adapter.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.config.AssistantProperties;
import dev.jagt.orchestrator.port.assistant.AssistantUnavailable;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class AssistantBreakerTest {

  private final Clock clock = mock(Clock.class);
  private final ReachLedger reach = new ReachLedger();
  private final AssistantBreaker breaker =
      new AssistantBreaker(
          AssistantProperties.empty()
              .withBreakerFailures(3)
              .withBreakerCooldown(Duration.ofMinutes(5)),
          clock,
          reach);
  private final BreakerProbeModel probe = new BreakerProbeModel(breaker, clock);

  @Test
  void staysClosedBelowTheFailureThreshold() {
    breaker.failed("529 overloaded");
    breaker.failed("529 overloaded");

    assertThatCode(breaker::admit).doesNotThrowAnyException();
    assertThat(reach.standing()).isEmpty();
  }

  @Test
  void refusesWithTheLastProviderErrorAfterThresholdFailuresInRow() {
    when(clock.instant()).thenReturn(Instant.ofEpochMilli(1_000L));
    breaker.failed("502 bad gateway");
    breaker.failed("502 bad gateway");
    breaker.failed("529 overloaded");

    assertThatThrownBy(breaker::admit)
        .isInstanceOf(AssistantUnavailable.class)
        .extracting(refused -> ((AssistantUnavailable) refused).lastCause())
        .isEqualTo("529 overloaded");
    assertThat(reach.standing())
        .containsExactly(
            new ReachLost("assistant", "local", List.of(), "assistant unavailable: 529 overloaded")
                .withRetryAt(301_000L));
  }

  @Test
  void successBetweenFailuresRestartsTheCount() {
    breaker.failed("529 overloaded");
    breaker.failed("529 overloaded");
    breaker.succeeded();
    breaker.failed("529 overloaded");
    breaker.failed("529 overloaded");

    assertThatCode(breaker::admit).doesNotThrowAnyException();
  }

  @Test
  void refusesUntilTheCooldownHasPassed() {
    when(clock.instant()).thenReturn(Instant.ofEpochMilli(0L));
    breaker.failed("529 overloaded");
    breaker.failed("529 overloaded");
    breaker.failed("529 overloaded");
    when(clock.instant()).thenReturn(Instant.ofEpochMilli(299_999L));

    assertThatThrownBy(breaker::admit).isInstanceOf(AssistantUnavailable.class);
  }

  @Test
  void closesWhenTheProbeSucceeds() {
    when(clock.instant()).thenReturn(Instant.ofEpochMilli(0L));
    breaker.failed("529 overloaded");
    breaker.failed("529 overloaded");
    breaker.failed("529 overloaded");
    when(clock.instant()).thenReturn(Instant.ofEpochMilli(300_001L));

    breaker.admit();
    breaker.succeeded();

    assertThat(reach.standing()).isEmpty();
    assertThatCode(breaker::admit).doesNotThrowAnyException();
  }

  @Test
  void reopensForAnotherCooldownWhenTheProbeFails() {
    when(clock.instant()).thenReturn(Instant.ofEpochMilli(0L));
    probe.probeAdmitted();

    breaker.failed("503 unavailable");

    assertThat(reach.standing())
        .containsExactly(
            new ReachLost("assistant", "local", List.of(), "assistant unavailable: 503 unavailable")
                .withRetryAt(600_001L));
  }

  @Test
  void logsTheFirstOpeningAndTheReopeningAfterFailedProbeApart() {
    when(clock.instant()).thenReturn(Instant.ofEpochMilli(0L));
    try (FakeLogCapture log = new FakeLogCapture(AssistantBreaker.class)) {
      probe.probeAdmitted();

      breaker.failed("503 unavailable");

      assertThat(log.events())
          .extracting(ILoggingEvent::getMessage)
          .filteredOn(message -> message.endsWith("opened"))
          .containsExactly("assistant breaker opened", "assistant breaker reopened");
    }
  }

  @Test
  void theReachStaysLostWhileTheProbeIsInFlight() {
    when(clock.instant()).thenReturn(Instant.ofEpochMilli(0L));
    breaker.failed("529 overloaded");
    breaker.failed("529 overloaded");
    breaker.failed("529 overloaded");
    when(clock.instant()).thenReturn(Instant.ofEpochMilli(300_001L));

    breaker.admit();

    assertThat(reach.standing()).hasSize(1);
  }

  @Test
  void refusesSecondReadWhileTheProbeIsInFlight() {
    when(clock.instant()).thenReturn(Instant.ofEpochMilli(0L));
    probe.probeAdmitted();

    assertThatThrownBy(breaker::admit).isInstanceOf(AssistantUnavailable.class);
  }

  @Test
  void anInconclusiveProbeLetsTheNextReadProbeAgain() {
    when(clock.instant()).thenReturn(Instant.ofEpochMilli(0L));
    probe.probeAdmitted();

    breaker.inconclusive();

    assertThatCode(breaker::admit).doesNotThrowAnyException();
  }
}
