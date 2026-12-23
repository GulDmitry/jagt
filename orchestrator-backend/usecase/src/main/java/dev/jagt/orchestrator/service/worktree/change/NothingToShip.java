package dev.jagt.orchestrator.service.worktree.change;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.RepoChange;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import lombok.RequiredArgsConstructor;

/** Whether ship would find nothing to send in a task. */
@RequiredArgsConstructor
public class NothingToShip {

  private final WorktreeChanges changes;

  /**
   * The task has a repository, none holds work and none has a request open. A repository git could
   * not read counts as holding work.
   */
  public boolean holds(TaskState task) {
    List<TaskRepo> placed = WorktreeRepos.placed(task);
    return !placed.isEmpty()
        && placed.stream().noneMatch(TaskRepo::hasReviewRequest)
        && changes.snapshot(task).values().stream().noneMatch(NothingToShip::holdsWork);
  }

  private static boolean holdsWork(RepoChange change) {
    return switch (change) {
      case RepoChange.Read read -> read.holdsWork();
      case RepoChange.Unreadable _ -> true;
    };
  }
}
