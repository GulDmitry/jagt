package dev.jagt.orchestrator.job.master;

import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** What a ship was pressed on, kept on the task's turn; none where git could not read the tree. */
@Component
@RequiredArgsConstructor
class ShipRecord {

  private final TurnMarks marks;
  private final WorktreeChanges changes;
  private final ShipContent content;

  void pressedOn(String taskId, TaskState task) {
    changes
        .state(task)
        .ifPresent(tree -> {
          marks.mark(taskId, TurnMarks.PRESSED_SHIP, content.with(task, tree));
          marks.shippedOn(taskId, tree);
        });
  }
}
