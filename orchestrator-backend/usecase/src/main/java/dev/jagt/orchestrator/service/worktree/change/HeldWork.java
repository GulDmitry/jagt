package dev.jagt.orchestrator.service.worktree.change;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.RepoChange;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * What the worktrees of a task hold. A repository git could not read counts as clean for an
 * uncommitted change, since a failed probe must not invert an agent's own report, and as holding
 * work for ship.
 */
@RequiredArgsConstructor
public class HeldWork {

  private final WorktreeChanges changes;

  /** Whether ANY repository holds an uncommitted change, a diff for the human to read. */
  public boolean uncommitted(TaskState task) {
    return changes.snapshot(task).values().stream().anyMatch(HeldWork::uncommittedIn);
  }

  /** The task has a repository, none holds work and none has a request open. */
  public boolean nothingToShip(TaskState task) {
    List<TaskRepo> placed = WorktreeRepos.placed(task);
    return !placed.isEmpty()
        && placed.stream().noneMatch(TaskRepo::hasReviewRequest)
        && changes.snapshot(task).values().stream().noneMatch(HeldWork::holdsWork);
  }

  private static boolean uncommittedIn(RepoChange change) {
    return change instanceof RepoChange.Read read && read.uncommitted();
  }

  private static boolean holdsWork(RepoChange change) {
    return !(change instanceof RepoChange.Read read) || read.holdsWork();
  }
}
