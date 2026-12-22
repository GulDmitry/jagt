package dev.jagt.orchestrator.job.stop;

import dev.jagt.orchestrator.flow.StatusSets;
import dev.jagt.orchestrator.job.review.TaskStacks;
import dev.jagt.orchestrator.port.StateEvents.StateWritten;
import dev.jagt.orchestrator.task.TaskState;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Stops a task's container stacks the moment it leaves the session's hands. */
@Component
@RequiredArgsConstructor
public class StackHandOver {

  private final TaskStacks stacks;

  @EventListener
  void observe(StateWritten written) {
    written
        .tasks()
        .forEach((id, task) -> {
          TaskState before = written.previous().get(id);
          if (before != null && handedOver(before, task)) {
            stacks.suspend(task);
          }
        });
  }

  private static boolean handedOver(TaskState before, TaskState now) {
    boolean enters =
        before.standing().status() != now.standing().status()
            && StatusSets.leftTheSession(now.standing().status());
    boolean stops = !before.work().stopped() && now.work().stopped();
    return enters || stops;
  }
}
