package dev.jagt.orchestrator.service.turn.end;

import dev.jagt.orchestrator.service.turn.TaskTurns;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.service.worktree.change.UncommittedWork;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Whether a turn changed the worktree, measured against the tree the previous turn ended on. */
@Service
@RequiredArgsConstructor
public class TurnTree {

  /** The tree state the last turn end saw. */
  public static final String ENDED_ON = "turn-end:tree";

  private final WorktreeChanges changes;
  private final TaskTurns turns;
  private final TurnMarks marks;

  /**
   * With no end seen yet, a tree holding uncommitted work counts as changed; a tree git cannot read
   * never does.
   */
  public boolean changedSinceLastEnd(String taskId, TaskState task) {
    Optional<String> now = changes.state(task);
    if (now.isEmpty()) {
      return false;
    }
    String before = turns.of(taskId).mark(ENDED_ON);
    marks.mark(taskId, ENDED_ON, now.get());
    return before == null ? new UncommittedWork(changes).any(task) : !before.equals(now.get());
  }
}
