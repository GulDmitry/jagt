package dev.jagt.orchestrator.job.reconcile;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.Budgets;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.review.AutoReviewCadence;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The budgets a tick decides on, read when it runs. */
@Component
@RequiredArgsConstructor
public class StepClocks {

  private final OrchestratorProperties properties;
  private final ConfigService config;
  private final Reach reach;

  public Budgets budgets() {
    return Budgets.uniform(properties.watchdog().staleAfter())
        .withHostRead(AutoReviewCadence.from(config.load().autoReview()).checksUnreadFor())
        .withReachLost(!reach.standing().isEmpty());
  }
}
