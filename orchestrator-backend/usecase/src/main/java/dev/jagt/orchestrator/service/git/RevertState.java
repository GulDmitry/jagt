package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Where a task's revert worktree stands: waiting, resolved, or still conflicted. */
@Component
@RequiredArgsConstructor
public class RevertState {

  private final GitCommands git;
  private final DeployWorktreePaths worktrees;
  private final WorktreeConflicts conflicts;

  boolean revertInProgress(Path revertWorktree) {
    return git.run(revertWorktree, List.of("git", "rev-parse", "-q", "--verify", "REVERT_HEAD"))
            .exitCode()
        == 0;
  }

  /**
   * A worktree this repository cut that holds a revert: one begun and conflicted, or begun and
   * committed.
   */
  boolean revertWaiting(
      Remote remote,
      Path projectPath,
      Path revertWorktree,
      String sourceBranch,
      String targetBranch) {
    return hasRevertWorktree(projectPath, sourceBranch)
        && (revertInProgress(revertWorktree)
            || !"0"
                .equals(
                    git.run(
                            revertWorktree,
                            List.of(
                                "git",
                                "rev-list",
                                "--count",
                                remote.track(targetBranch) + "..HEAD"))
                        .expectSuccess("git rev-list count HEAD in " + revertWorktree)
                        .stdout()
                        .trim()));
  }

  public boolean hasRevertWorktree(Path projectPath, String sourceBranch) {
    return git.worktreeOwner(revertWorktreePath(projectPath, sourceBranch))
        .filter(owner -> Directories.sameDirectory(owner, projectPath))
        .isPresent();
  }

  /**
   * Whether the conflict left in this task's revert worktree is resolved in full: nothing unmerged
   * or edited past what was staged.
   */
  public boolean revertResolved(Path projectPath, String sourceBranch) {
    Path revertWorktree = revertWorktreePath(projectPath, sourceBranch);
    return hasRevertWorktree(projectPath, sourceBranch)
        && conflicts.unmergedPaths(revertWorktree).isBlank()
        && git.run(revertWorktree, List.of("git", "diff", "--quiet")).exitCode() == 0;
  }

  /**
   * The paths still unmerged in this task's revert worktree, one per line; blank when none, or when
   * it is gone.
   */
  public String revertUnmerged(Path projectPath, String sourceBranch) {
    return hasRevertWorktree(projectPath, sourceBranch)
        ? conflicts.unmergedPaths(revertWorktreePath(projectPath, sourceBranch))
        : "";
  }

  public Conflict.Progress revertProgress(Path projectPath, String sourceBranch) {
    return conflicts.progress(revertWorktreePath(projectPath, sourceBranch));
  }

  /**
   * git's own revert message is the marker, so a revert made by hand counts too; blank when none.
   */
  String revertOf(Path revertWorktree, String commit) {
    return git.run(
            revertWorktree,
            List.of(
                "git",
                "log",
                "--fixed-strings",
                "--grep=This reverts commit " + commit,
                "--format=%H",
                "-1"))
        .expectSuccess("git log (revert search) in " + revertWorktree)
        .stdout()
        .trim();
  }

  /**
   * Where a revert is staged — separate from the deploy worktree, which may be sitting in a
   * conflict.
   */
  public Path revertWorktreePath(Path projectPath, String sourceBranch) {
    return worktrees.revert(projectPath, sourceBranch);
  }
}
