package dev.jagt.orchestrator.job.reconcile;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.Budgets;
import dev.jagt.orchestrator.job.deploy.DeployCheckJob;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.review.AutoReviewCadence;
import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.time.Duration;
import java.util.Comparator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The budgets a tick decides on, read when it runs; a verification's is the longest project's
 * verify timeout and one watchdog wait on top, a run beating at each of its commands.
 */
@Component
@RequiredArgsConstructor
public class StepClocks {

  private final OrchestratorProperties properties;
  private final ConfigService config;
  private final Reach reach;

  public Budgets budgets() {
    Duration stale = properties.watchdog().staleAfter();
    return Budgets.uniform(stale)
        .withVerification(longestVerify().plus(stale))
        .withHostRead(AutoReviewCadence.from(config.load().autoReview()).checksUnreadFor())
        .withInfraRerun(Duration.ZERO)
        .withDeploy(DeployCheckJob.READ_EVERY.multipliedBy(ChecksUnread.CEILING))
        .withReachLost(!reach.standing().isEmpty());
  }

  private Duration longestVerify() {
    return config.load().projects().values().stream()
        .map(ProjectConfig::verifyTimeoutOrDefault)
        .max(Comparator.naturalOrder())
        .orElse(Duration.ZERO);
  }
}
