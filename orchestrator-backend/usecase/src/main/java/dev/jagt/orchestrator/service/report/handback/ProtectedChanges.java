package dev.jagt.orchestrator.service.report.handback;

import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.service.worktree.change.KeptPaths;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The protected change a task last stopped on, as its path and the tree it stood in. A lift accepts
 * that change, so the same change stops the task no more.
 */
@Component
@RequiredArgsConstructor
class ProtectedChanges {

  static final String STOPPED_ON = "protected-path:stopped-on";

  private final TurnMarks marks;
  private final WorktreeDiffs diffs;

  boolean accepted(TaskState task, String path) {
    return !KeptPaths.UNREAD.equals(path)
        && keyOf(task, path).equals(task.work().turnOrNone().mark(STOPPED_ON));
  }

  void stoppedOn(String taskId, TaskState task, String path) {
    if (!KeptPaths.UNREAD.equals(path)) {
      marks.mark(taskId, STOPPED_ON, keyOf(task, path));
    }
  }

  private String keyOf(TaskState task, String path) {
    return path + "\n" + diffs.reviewKey(task);
  }
}
