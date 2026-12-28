package dev.jagt.orchestrator.adapter.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.config.AssistantProperties;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class AssistantBreakerClosingTest {

  private final Clock clock = mock(Clock.class);
  private final AssistantBreaker breaker =
      new AssistantBreaker(
          AssistantProperties.empty()
              .withBreakerFailures(3)
              .withBreakerCooldown(Duration.ofMinutes(5)),
          clock,
          new ReachLedger());
  private final BreakerProbeModel probe = new BreakerProbeModel(breaker, clock);

  @Test
  void logsTheClosingWithTheStateItLeftAndTheCauseItEnds() {
    when(clock.instant()).thenReturn(Instant.ofEpochMilli(0L));
    try (FakeLogCapture log = new FakeLogCapture(AssistantBreaker.class)) {
      probe.probeAdmitted();

      breaker.succeeded();

      assertThat(log.events())
          .filteredOn(event -> "assistant breaker closed".equals(event.getMessage()))
          .flatExtracting(ILoggingEvent::getKeyValuePairs)
          .extracting(pair -> pair.key + "=" + pair.value)
          .containsExactly("previous=half_open", "cause=529 overloaded");
    }
  }

  @Test
  void endsTheLostReachWhenTheProbeSucceeds() {
    when(clock.instant()).thenReturn(Instant.ofEpochMilli(0L));
    try (FakeLogCapture log = new FakeLogCapture(ReachLedger.class)) {
      probe.probeAdmitted();

      breaker.succeeded();

      assertThat(log.events()).extracting(ILoggingEvent::getMessage).contains("reach restored");
    }
  }
}
