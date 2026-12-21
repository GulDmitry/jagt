package dev.jagt.orchestrator.job.reconcile;

import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.service.StateService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * A claim left unanswered past its deadline is undone and claimed once more; past it again, the
 * task is left to the human to judge.
 */
@Service
@RequiredArgsConstructor
public class JudgeRoundEffect implements StepEffect {

  private final StandingClaims claims;
  private final StateService state;

  @Override
  public ProgressStep step() {
    return new ProgressStep.JudgeRound();
  }

  @Override
  public void rerun(String taskId) {}

  @Override
  public void retry(String taskId) {
    claims.retryClaim(taskId);
  }

  @Override
  public void restart(String taskId) {}

  @Override
  public void handBack(String taskId, long statusSince) {
    state
        .task(state.canonicalTaskId(taskId))
        .filter(task -> task.standing().statusSince() == statusSince)
        .ifPresent(_ -> claims.leaveClaim(taskId));
  }
}
