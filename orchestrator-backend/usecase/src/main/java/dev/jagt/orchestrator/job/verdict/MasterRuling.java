package dev.jagt.orchestrator.job.verdict;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ReviewKind;
import dev.jagt.orchestrator.task.TaskState;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** What a verdict does: a plan that holds is the plan verdicts', every other one the round's. */
@Service
@RequiredArgsConstructor
public class MasterRuling {

  private final MasterVerdicts verdicts;
  private final MasterPlanVerdicts plans;

  /** Whether the verdict moved anything, and how the records it kept were written. */
  public Acted act(
      String taskId, TaskState task, MasterVerdict verdict, ConfigFile.ArbiterConfig config) {
    boolean ready = verdict.kind() == ReviewKind.READY;
    if (ready && StageStatuses.holdsPlan(task.standing().status())) {
      return plans.holds(taskId, task, verdict, config);
    }
    return verdicts.act(taskId, task, verdict, config);
  }
}
