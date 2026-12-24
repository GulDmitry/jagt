package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.CapabilityInterceptor;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.TaskStore;
import java.util.function.Supplier;

/** Refuses {@code action} on a task whose human withholds it: the one gate every path crosses. */
public record WithheldPrecondition(TaskAction action, TaskStore tasks)
    implements CapabilityInterceptor {

  @Override
  public int order() {
    return Integer.MIN_VALUE;
  }

  @Override
  public Outcome around(String taskId, Supplier<Outcome> work) {
    boolean withheld =
        tasks.task(taskId).map(task -> task.ticket().withholds(action.id())).orElse(false);
    if (withheld) {
      throw Refusal.byState(
          "`"
              + action.id()
              + "` is withheld on "
              + taskId
              + ": `release "
              + taskId
              + " "
              + action.id()
              + "` lifts it.");
    }
    return work.get();
  }
}
