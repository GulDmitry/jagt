package dev.jagt.orchestrator.service.usage;

import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import java.util.Optional;

public record TestUsageLimitsBuilder(Optional<SubscriptionUsage> source) {

  public static TestUsageLimitsBuilder usageLimits() {
    return new TestUsageLimitsBuilder(Optional.empty());
  }

  public UsageLimits build() {
    return new UsageLimits(source);
  }
}
