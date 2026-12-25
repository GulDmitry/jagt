package dev.jagt.orchestrator.service.report.handback;

import dev.jagt.orchestrator.service.OwedStops;
import dev.jagt.orchestrator.service.worktree.change.KeptPaths;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.stop.TaskStop;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * A hand-back whose diff changes a path its project protects owes the task a stop, unless the task
 * stopped on that same change already.
 */
@Component
@RequiredArgsConstructor
public class ProtectedHandBack {

  private final KeptPaths kept;
  private final OwedStops owed;
  private final ProtectedChanges changes;

  public void stopIfChanged(String taskId, TaskState task) {
    kept.touched(task, ProjectConfig::protectedPaths)
        .filter(path -> !changes.accepted(task, path))
        .ifPresent(path -> {
          owed.owe(taskId, TaskStop.Trigger.PROTECTED_PATH, path);
          changes.stoppedOn(taskId, task, path);
        });
  }
}
