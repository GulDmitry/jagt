package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.task.stop.TaskStop;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Records a stop a writer owes the reconcile row, which writes it on its next tick. */
@Service
@RequiredArgsConstructor
public class OwedStops {

  private final StateService state;
  private final Clock clock;

  public void owe(String taskId, TaskStop.Trigger trigger, String evidence) {
    String id = state.canonicalTaskId(taskId);
    state.updateTask(
        id,
        task ->
            task.withStanding(
                s -> s.withPendingStop(new TaskStop(trigger, clock.millis(), evidence))));
  }
}
