package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.StepPolicy;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Records a stop the task owes; every stop owed stays until it is written. */
@Service
@RequiredArgsConstructor
public class OwedStops {

  private final StateService state;
  private final Clock clock;

  public void owe(String taskId, TaskStop.Trigger trigger, String evidence) {
    String id = state.canonicalTaskId(taskId);
    state.reduce(
        id,
        (reducer, task) ->
            reducer.books().stopOwed(task, StepPolicy.stop(trigger, clock.millis(), evidence)));
  }
}
