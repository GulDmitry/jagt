package dev.jagt.orchestrator.job.usage;

import dev.jagt.orchestrator.config.UsageLimitsProperties;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import dev.jagt.orchestrator.service.usage.UsageLimits;
import java.time.Clock;
import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/** Tells, never gates: nothing here refuses or slows a task. */
@Service
@ConditionalOnProperty(
    name = "orchestrator.usage-limits.enabled",
    havingValue = "true",
    matchIfMissing = true)
public class UsageLimitsJob implements BackgroundJob {

  private final UsageLimits limits;
  private final Notifications notifications;
  private final Duration every;
  private final UsageAlerts alerts;
  private final Clock clock;

  public UsageLimitsJob(
      UsageLimits limits,
      Notifications notifications,
      UsageLimitsProperties properties,
      UsageAlerts alerts,
      Clock clock) {
    this.limits = limits;
    this.notifications = notifications;
    this.every = properties.every();
    this.alerts = alerts;
    this.clock = clock;
  }

  @Override
  public String id() {
    return "usage";
  }

  @Override
  public String describe() {
    return "read the subscription's limits and say when one fills or paid usage starts";
  }

  @Override
  public Duration every() {
    return every;
  }

  @Override
  public JobOutcome run() {
    return limits
        .refresh(clock.instant())
        .map(UsageLimits.Reading::answer)
        .filter(SubscriptionUsage.Read.class::isInstance)
        .map(answer -> {
          UsageAlerts.Told told = alerts.after(((SubscriptionUsage.Read) answer).snapshot());
          told.due().forEach(notifications::send);
          return JobOutcome.of(told.kept());
        })
        .orElseGet(JobOutcome::ran);
  }
}
