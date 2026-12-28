package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.service.OneLine;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Removes a task's worktrees and the branches under them. */
@Component
@RequiredArgsConstructor
@Slf4j
public class WorktreeDisposal {

  private final GitCommands git;
  private final HostMachine host;
  private final WorktreeRemoval removal;
  private final WorktreeTeardown teardown;

  /**
   * Runs the repository's teardown first, outside the repository lock it may hold for minutes.
   * Deletes {@code branchToDelete} too when non-null. Best-effort: failures are logged, not thrown.
   */
  public void removeWorktree(
      Path projectPath, Path worktreePath, @Nullable String branchToDelete, Teardown ending) {
    teardown.run(ending, worktreePath);
    git.locked(projectPath, () -> removeUnderLock(projectPath, worktreePath, branchToDelete));
  }

  /**
   * Of a directory a prior run left where a worktree is to be cut: what its commands began ends
   * before the cut clears it.
   */
  public void teardownLeftover(Teardown ending, Path worktreePath) {
    teardown.run(ending, worktreePath);
  }

  private void removeUnderLock(
      Path projectPath, Path worktreePath, @Nullable String branchToDelete) {
    removal.stopContainers(worktreePath);
    removal.reap(worktreePath);
    var removed =
        git.run(
            projectPath, List.of("git", "worktree", "remove", "--force", worktreePath.toString()));
    if (removed.exitCode() != 0) {
      // git often unregisters the worktree and still fails to delete the directory, leaking
      // it.
      log.atWarn()
          .setMessage("git worktree remove failed")
          .addKeyValue("path", worktreePath)
          .addKeyValue("exit", removed.exitCode())
          .addKeyValue("cause", OneLine.clipped(removed.stderr()))
          .addKeyValue("effect", "pruned and deleted")
          .log();
      git.run(projectPath, List.of("git", "worktree", "prune"));
    }
    removal.forceDeleteDir(worktreePath);
    if (branchToDelete != null) {
      var branch = git.run(projectPath, List.of("git", "branch", "-D", branchToDelete));
      if (branch.exitCode() != 0) {
        log.atWarn()
            .setMessage("git branch delete failed")
            .addKeyValue("branch", branchToDelete)
            .addKeyValue("cause", OneLine.clipped(branch.stderr()))
            .log();
      }
    }
  }

  /** Best-effort: nothing is thrown when the removal fails. */
  public void removeDeployWorktreeIfPresent(
      Path projectPath, Path deployWorktree, String sourceBranch) {
    if (!Files.isDirectory(deployWorktree)) {
      return;
    }
    git.locked(
        projectPath,
        () ->
            removal.removeWorktreeAndBranch(
                projectPath, deployWorktree, TaskBranches.deploy(sourceBranch)));
  }

  /**
   * A diff checkout outlives the viewer that opened it, and only the task's own retirement knows it
   * is over.
   */
  public void removeDiffWorktrees(Path projectPath, String taskId, String project) {
    git.locked(
        projectPath,
        () ->
            DiffCheckouts.diffWorktreePaths(host, taskId, project)
                .forEach(temp -> removal.clearWorktreePath(projectPath, temp)));
  }

  /**
   * Of a repository nobody can name any more: the directories go, and git prunes what pointed at
   * them.
   */
  public void discardDiffWorktrees(String taskId, String project) {
    DiffCheckouts.diffWorktreePaths(host, taskId, project).forEach(removal::forceDeleteDir);
  }
}
