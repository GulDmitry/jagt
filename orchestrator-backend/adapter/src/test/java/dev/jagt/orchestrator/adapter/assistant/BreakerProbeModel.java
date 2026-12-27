package dev.jagt.orchestrator.adapter.assistant;

import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;

final class BreakerProbeModel {

  private final AssistantBreaker breaker;
  private final Clock clock;

  BreakerProbeModel(AssistantBreaker breaker, Clock clock) {
    this.breaker = breaker;
    this.clock = clock;
  }

  void probeAdmitted() {
    breaker.failed("529 overloaded");
    breaker.failed("529 overloaded");
    breaker.failed("529 overloaded");
    when(clock.instant()).thenReturn(Instant.ofEpochMilli(300_001L));
    breaker.admit();
  }
}
