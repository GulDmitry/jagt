package dev.jagt.orchestrator.job.usage;

import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static dev.jagt.orchestrator.service.usage.TestUsageLimitsBuilder.usageLimits;

import dev.jagt.orchestrator.port.agent.role.AgentWords;
import dev.jagt.orchestrator.service.StateService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

public record TestRateLimitEndingBuilder(StateService state) {

  public static TestRateLimitEndingBuilder rateLimitEnding(StateService state) {
    return new TestRateLimitEndingBuilder(state);
  }

  public RateLimitEnding build() {
    Clock clock = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC);
    return new RateLimitEnding(
        usageLimits().build(),
        new AgentWords() {},
        taskStops().endings(state, clock),
        state,
        clock);
  }
}
