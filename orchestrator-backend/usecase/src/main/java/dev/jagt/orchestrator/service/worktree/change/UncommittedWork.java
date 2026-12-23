package dev.jagt.orchestrator.service.worktree.change;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.RepoChange;
import lombok.RequiredArgsConstructor;

/**
 * Whether ANY repository of a task holds an uncommitted change, since one changed file anywhere is
 * a diff for the human to read. A repository git could not read counts as clean: a failed probe
 * must not invert an agent's own report.
 */
@RequiredArgsConstructor
public class UncommittedWork {

  private final WorktreeChanges changes;

  public boolean any(TaskState task) {
    return changes.snapshot(task).values().stream().anyMatch(UncommittedWork::uncommitted);
  }

  private static boolean uncommitted(RepoChange change) {
    return switch (change) {
      case RepoChange.Read read -> read.uncommitted();
      case RepoChange.Unreadable _ -> false;
    };
  }
}
