package dev.jagt.orchestrator.service.presence;

import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.With;

@With
public record TestSubscriptionUsageBuilder(Instant reset) {

  public static TestSubscriptionUsageBuilder subscriptionUsage() {
    return new TestSubscriptionUsageBuilder(Instant.parse("2026-10-19T15:00:00Z"));
  }

  public SubscriptionUsage fullWindow() {
    return () ->
        new SubscriptionUsage.Read(
            new SubscriptionUsage.Snapshot(
                List.of(new SubscriptionUsage.Window("5h", 100, Optional.of(reset))),
                Optional.empty()));
  }
}
