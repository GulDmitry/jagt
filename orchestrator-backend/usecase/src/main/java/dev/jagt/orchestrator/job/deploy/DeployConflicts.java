package dev.jagt.orchestrator.job.deploy;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.deploy.DeployFacts;
import dev.jagt.orchestrator.service.deploy.DeployTargets;
import dev.jagt.orchestrator.service.git.DeployState;
import dev.jagt.orchestrator.service.git.RevertState;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Conflict;
import java.nio.file.Path;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DeployConflicts {

  private final DeployTargets deployTargets;
  private final DeployState deployState;
  private final RevertState revertState;

  /** The worktree {@code task} waits in, where it was handed back from a deploy conflict. */
  public Optional<WaitingConflict> waiting(String taskId, TaskState task) {
    return deployTargets
        .stopped(task)
        .filter(_ -> !task.work().paused())
        .filter(target -> holds(task, taskId, target))
        .map(target -> conflict(taskId, task, target));
  }

  private boolean holds(TaskState task, String taskId, DeployTargets.Target target) {
    return Facts.revertConflicted(task)
        ? revertState.hasRevertWorktree(target.path(), taskId)
        : deployState.hasDeployWorktree(target.path(), taskId);
  }

  private WaitingConflict conflict(String taskId, TaskState task, DeployTargets.Target target) {
    if (Facts.revertConflicted(task)) {
      return new WaitingConflict(
          revertState.revertWorktreePath(target.path(), taskId),
          revertState.revertResolved(target.path(), taskId),
          revertState.revertProgress(target.path(), taskId),
          null,
          true,
          SessionStanding.of(task));
    }
    Path worktree = deployState.deployWorktreePath(target.path(), taskId);
    return new WaitingConflict(
        worktree,
        deployState.deployResolved(target.path(), taskId, target.deployBranch()),
        deployState.deployProgress(target.path(), taskId),
        DeployFacts.handedBackForItsPipeline(task) ? task.standing().message() : null,
        false,
        SessionStanding.of(task));
  }

  /**
   * {@code red} is the line of a deploy handed back for its pipeline, null for a merge that
   * conflicts; {@code revert} is a revert's conflict, whose worktree is the revert's; {@code read}
   * is where the task stood when the conflict was found.
   */
  public record WaitingConflict(
      Path worktree,
      boolean resolved,
      Conflict.Progress progress,
      @Nullable String red,
      boolean revert,
      SessionStanding read) {}
}
