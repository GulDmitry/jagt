package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.StepPolicy;
import dev.jagt.orchestrator.service.OwedStops;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.StopEndings;
import dev.jagt.orchestrator.task.stop.TaskStop;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The stops the act brake's halt sets on the open tasks, ended once `act` is restored. */
@Component
@RequiredArgsConstructor
public class BrakeStops {

  private static final String HALTED = "the act brake halted the Master: ";

  private final StateService state;
  private final OwedStops owed;
  private final StopEndings endings;

  /** Each open task no stop holds stops unowned: the halt hands the Master's moves to no one. */
  void halted(String cause) {
    state
        .tasks()
        .forEach((taskId, task) -> {
          if (!task.work().stopped() && !StageStatuses.finished(task.standing().status())) {
            owed.owe(
                taskId, StepPolicy.StopRow.UNOWNED.due(HALTED + cause + "; `act` restores it"));
          }
        });
  }

  /** Ends each stop the halt set. */
  void restored() {
    state
        .tasks()
        .forEach((taskId, task) -> {
          TaskStop stop = task.work().stop();
          if (stop != null
              && stop.trigger() == TaskStop.Trigger.UNOWNED
              && stop.evidence().startsWith(HALTED)) {
            endings.endOnOwned(taskId);
          }
        });
  }
}
