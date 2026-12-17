package dev.jagt.orchestrator.service.worktree.change;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.ProjectConfig;

/**
 * A task cut from a parent feature branch merges back into it, not into that repository's
 * configured base.
 */
public final class TargetBranch {

  private TargetBranch() {}

  public static String of(TaskState task, ProjectConfig project) {
    return project.gitRemote().branchOf(task.ticket().baseBranchOr(project.baseBranch()));
  }
}
