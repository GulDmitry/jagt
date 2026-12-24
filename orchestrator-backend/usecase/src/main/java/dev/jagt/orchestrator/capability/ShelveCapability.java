package dev.jagt.orchestrator.capability;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.capability.TaskCapability;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.StateService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ShelveCapability implements TaskCapability {

  private final StateService state;

  @Override
  public TaskAction action() {
    return TaskAction.SHELVE;
  }

  @Override
  public Outcome run(String taskId) {
    boolean on =
        !state.task(taskId).orElseThrow(() -> Refusal.noSuchTask(taskId)).ticket().shelved();
    state.reduce(taskId, (reducer, task) -> reducer.records().shelfSet(task, on));
    return Outcome.ok(
        on
            ? "shelve " + taskId + ": it is on the shelf until you take it back"
            : "shelve " + taskId + ": it is back in its own group");
  }
}
