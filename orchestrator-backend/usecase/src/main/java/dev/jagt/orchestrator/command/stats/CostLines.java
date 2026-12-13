package dev.jagt.orchestrator.command.stats;

import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import dev.jagt.orchestrator.service.task.FinishedTasks;
import dev.jagt.orchestrator.service.usage.UsageLimits;
import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.usage.CostPerAcceptedTask;
import dev.jagt.orchestrator.task.usage.DeployedCost;
import dev.jagt.orchestrator.task.usage.WeeklyRate;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The closing cost lines of `stats`, over the finished tasks. */
@Component
@RequiredArgsConstructor
public class CostLines {

  private static final Duration WEEK = Duration.ofDays(7);

  private final FinishedTasks finished;
  private final UsageLimits limits;
  private final Clock clock;

  String render() {
    List<FinishedTask> done = finished.all();
    long weekStart = clock.millis() - WEEK.toMillis() + 1;
    return costPerDeployed(DeployedCost.over(done), weeklyRate(done))
        + costPerAccepted(CostPerAcceptedTask.over(done, weekStart));
  }

  private Optional<WeeklyRate> weeklyRate(List<FinishedTask> done) {
    return limits
        .last()
        .map(UsageLimits.Reading::answer)
        .flatMap(answer ->
            answer instanceof SubscriptionUsage.Read read ? Optional.of(read) : Optional.empty())
        .flatMap(read ->
            read.snapshot().windows().stream()
                .filter(window -> "week".equals(window.name()))
                .findFirst())
        .flatMap(window ->
            window
                .resetsAt()
                .flatMap(resets ->
                    WeeklyRate.over(
                        window.percentUsed(),
                        resets.minus(WEEK),
                        Instant.ofEpochMilli(clock.millis()),
                        done)));
  }

  static String costPerDeployed(DeployedCost cost, Optional<WeeklyRate> rate) {
    if (cost.known() == 0) {
      return "cost per deployed task: unknown ("
          + cost.deployed()
          + " deployed, none with a known spend)\n";
    }
    return String.format(
        Locale.ROOT,
        "cost per deployed task: median %s, p90 %s (%d of %d deployed with a known spend)%n",
        money(cost.median(), cost.lowerBound(), rate),
        money(cost.p90(), cost.lowerBound(), rate),
        cost.known(),
        cost.deployed());
  }

  private static String money(double usd, boolean lowerBound, Optional<WeeklyRate> rate) {
    return String.format(
        Locale.ROOT,
        "%s%.2f USD (%s)",
        lowerBound ? "≥ " : "",
        usd,
        rate.map(r ->
                String.format(
                    Locale.ROOT, "%s%.1f %% of a week", lowerBound ? "≥ " : "", r.shareOf(usd)))
            .orElse("share of a week unknown"));
  }

  static String costPerAccepted(CostPerAcceptedTask week) {
    String counts = "(" + week.shipped() + " shipped of " + week.finished() + " finished)";
    return week.perAccepted()
        .map(cost ->
            String.format(
                Locale.ROOT,
                "cost per accepted task, last 7 days: %s%.2f USD %s%n",
                week.lowerBound() ? "≥ " : "",
                cost,
                counts))
        .orElse("cost per accepted task, last 7 days: unknown " + counts + "\n");
  }
}
