package dev.jagt.orchestrator.job.master;

import dev.jagt.orchestrator.job.verdict.MasterAnswers;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.StopLifts;
import dev.jagt.orchestrator.service.turn.TaskMovedOn;
import dev.jagt.orchestrator.task.stop.StopDue;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * What the Master does with a stop it decides: lift it, send the session back to work where it says
 * how, or leave it unowned.
 */
@Component
@RequiredArgsConstructor
class MasterStopMoves {

  private final MasterPress press;
  private final MasterAnswers answers;
  private final StateService stateService;
  private final StopLifts stops;

  /** False where the press was refused. */
  boolean lift(String taskId) {
    return press.lift(taskId);
  }

  /** The stop keyed {@code key} re-typed {@code due}; false where another stands or none. */
  boolean unowned(String taskId, String key, StopDue due) {
    return stops.retyped(taskId, key, due).isPresent();
  }

  /**
   * The task as the lift left it, told {@code instruction}; false where the telling was refused or
   * the task moved on.
   */
  boolean returned(String taskId, String instruction) {
    try {
      return stateService
          .task(taskId)
          .filter(task -> !task.work().stopped())
          .map(task -> answers.stopReturned(taskId, task, instruction))
          .orElse(false);
    } catch (TaskMovedOn _) {
      return false;
    }
  }
}
