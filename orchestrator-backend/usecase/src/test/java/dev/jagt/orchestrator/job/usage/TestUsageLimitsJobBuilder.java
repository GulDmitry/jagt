package dev.jagt.orchestrator.job.usage;

import dev.jagt.orchestrator.config.UsageLimitsProperties;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.service.usage.UsageLimits;
import java.nio.file.Path;
import java.time.Clock;
import lombok.With;

@With
public record TestUsageLimitsJobBuilder(Path alerts) {

  public static TestUsageLimitsJobBuilder usageLimitsJob() {
    return new TestUsageLimitsJobBuilder(Path.of("/state/usage-alerts"));
  }

  public UsageLimitsJob build(UsageLimits limits, Notifications notifications, Clock clock) {
    UsageLimitsProperties properties = UsageLimitsProperties.defaults();
    return new UsageLimitsJob(
        limits,
        notifications,
        properties,
        new UsageAlerts(properties.thresholds(), properties.paidThresholds(), alerts),
        clock);
  }
}
