package dev.jagt.orchestrator.service.worktree.change;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;

/** Whether ship would find nothing to send in a task. */
@RequiredArgsConstructor
public class NothingToShip {

  private final WorktreeChanges changes;
  private final ConfigService configService;

  /**
   * The task has a repository, none holds work and none has a request open. A worktree git cannot
   * answer for counts as holding work.
   */
  public boolean holds(TaskState task) {
    List<TaskRepo> placed = WorktreeRepos.placed(task);
    return !placed.isEmpty()
        && placed.stream()
            .noneMatch(repo ->
                repo.hasReviewRequest()
                    || changes.holdsWork(
                        Objects.requireNonNull(repo.project()),
                        Objects.requireNonNull(repo.worktreePath()),
                        TargetBranch.of(task, configService.project(repo.project()))));
  }
}
