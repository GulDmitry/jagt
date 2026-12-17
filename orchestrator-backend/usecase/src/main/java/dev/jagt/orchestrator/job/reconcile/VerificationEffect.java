package dev.jagt.orchestrator.job.reconcile;

import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * A run silent past its deadline waits for the next run; silent twice, the task is handed to the
 * human, saying the verification did not run. A failure on a tree already failed stops the task.
 */
@Service
@RequiredArgsConstructor
public class VerificationEffect implements StepEffect {

  static final String NOT_RUN = "verification did not run: no verdict came within its deadline";

  private final VerificationStops stops;
  private final AgentStatusReports statusReports;
  private final StateService state;

  @Override
  public ProgressStep step() {
    return new ProgressStep.Verifying();
  }

  @Override
  public void rerun(String taskId) {}

  @Override
  public void repeated(String taskId) {
    stops.stopOnRepeat(taskId);
  }

  @Override
  public void retry(String taskId) {}

  @Override
  public void restart(String taskId) {}

  @Override
  public void handBack(String taskId, long statusSince) {
    state
        .task(taskId)
        .filter(task ->
            StageStatuses.awaitingVerification(task.standing().status())
                && task.standing().statusSince() == statusSince)
        .ifPresent(_ -> statusReports.verified(true, NOT_RUN, taskId));
  }
}
