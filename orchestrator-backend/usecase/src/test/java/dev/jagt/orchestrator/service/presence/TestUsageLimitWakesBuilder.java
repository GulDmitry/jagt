package dev.jagt.orchestrator.service.presence;

import static dev.jagt.orchestrator.service.presence.TestSubscriptionUsageBuilder.subscriptionUsage;
import static dev.jagt.orchestrator.testing.TestSessionRolesBuilder.sessionRoles;

import dev.jagt.orchestrator.config.UsageLimitsProperties;
import dev.jagt.orchestrator.service.usage.TestUsageLimitsBuilder;
import dev.jagt.orchestrator.service.usage.UsageLimitWakes;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import lombok.With;

@With
public record TestUsageLimitWakesBuilder(Instant reset) {

  public static TestUsageLimitWakesBuilder usageLimitWakes() {
    return new TestUsageLimitWakesBuilder(Instant.parse("2026-10-19T15:00:00Z"));
  }

  public UsageLimitWakes build(SessionWakes wakes, Clock clock) {
    return new UsageLimitWakes(
        new TestUsageLimitsBuilder(Optional.of(subscriptionUsage().withReset(reset).fullWindow()))
            .build(),
        UsageLimitsProperties.defaults().withWakeOnReset(true),
        wakes,
        clock,
        sessionRoles().build());
  }
}
