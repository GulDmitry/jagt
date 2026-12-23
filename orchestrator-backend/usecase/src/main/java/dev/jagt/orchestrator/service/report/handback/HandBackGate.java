package dev.jagt.orchestrator.service.report.handback;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.StandInStatuses;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.protocol.Reported;
import dev.jagt.orchestrator.service.HandBackDue;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** A hand-back is let through only with the notes the next session starts from. */
@Component
@RequiredArgsConstructor
public class HandBackGate {

  private final StateService stateService;
  private final HandBackDue due;
  private final ProtectedHandBack protectedPaths;

  /** The task a reply hands back, or empty for a reply that hands nothing back. */
  public Optional<TaskState> admit(Optional<Reported> accepted, String taskId) {
    Optional<TaskState> handedBack =
        accepted
            .map(Reported::status)
            .filter(status ->
                StandInStatuses.readByTheArbiter(status) && !StageStatuses.holdsPlan(status))
            .flatMap(_ -> stateService.task(taskId));
    handedBack
        .flatMap(due::invalid)
        .ifPresent(invalid -> {
          throw new IllegalArgumentException(invalid);
        });
    handedBack
        .flatMap(task -> due.owed(taskId, task))
        .ifPresent(owed -> {
          throw Refusal.byState(owed);
        });
    return handedBack;
  }

  public void landed(String taskId, TaskState task) {
    protectedPaths.stopIfChanged(taskId, task);
  }
}
