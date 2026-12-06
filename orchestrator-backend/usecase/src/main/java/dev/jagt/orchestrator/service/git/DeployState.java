package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Where a task's deploy worktree stands: waiting, resolved, or still conflicted. */
@Component
@RequiredArgsConstructor
public class DeployState {

  private final GitCommands git;
  private final DeployWorktreePaths worktrees;
  private final WorktreeConflicts conflicts;

  /**
   * Whether the leftover worktree holds work of the human's: a resolution staged, committed, or
   * part done. One still exactly as the conflict left it, or one the merge was aborted in, holds
   * none.
   */
  boolean humanWorkWaiting(Remote remote, Path deployWorktree, String targetBranch) {
    if (!conflicts.unmergedPaths(deployWorktree).isBlank()) {
      return partlyResolved(deployWorktree);
    }
    return mergeInProgress(deployWorktree)
        || resolutionCommitted(remote, deployWorktree, targetBranch)
        || stagedFix(deployWorktree);
  }

  /** A change staged on the deploy branch as it stands, which no merge is in progress to own. */
  boolean stagedFix(Path deployWorktree) {
    return git.run(deployWorktree, List.of("git", "diff", "--cached", "--quiet")).exitCode() != 0;
  }

  /**
   * Whether the conflict left in this task's deploy worktree is resolved in full: nothing unmerged,
   * nothing edited past what was staged, and the merge still standing or committed.
   */
  public boolean deployResolved(Path projectPath, String sourceBranch, String targetBranch) {
    Remote remote = git.remote(projectPath);
    Path deployWorktree = deployWorktreePath(projectPath, sourceBranch);
    return hasDeployWorktree(projectPath, sourceBranch)
        && conflicts.unmergedPaths(deployWorktree).isBlank()
        && git.run(deployWorktree, List.of("git", "diff", "--quiet")).exitCode() == 0
        && mergeResolved(remote, deployWorktree, targetBranch);
  }

  boolean mergeResolved(Remote remote, Path deployWorktree, String targetBranch) {
    return mergeInProgress(deployWorktree)
        || resolutionCommitted(remote, deployWorktree, targetBranch)
        || stagedFix(deployWorktree);
  }

  /**
   * Where the resolution in this task's deploy worktree stands; any edit, staged or not, changes
   * the digest.
   */
  public Conflict.Progress deployProgress(Path projectPath, String sourceBranch) {
    return conflicts.progress(deployWorktreePath(projectPath, sourceBranch));
  }

  /** A conflicted path already added is the human's work, and no press of theirs throws it away. */
  boolean partlyResolved(Path deployWorktree) {
    return git.run(deployWorktree, List.of("git", "status", "--porcelain"))
        .expectSuccess("git status in " + deployWorktree)
        .stdout()
        .lines()
        .anyMatch(line -> !line.isBlank() && "MADRC".indexOf(line.charAt(0)) >= 0);
  }

  /**
   * A resolution committed by hand. The first parent must sit on the target: a worktree cut for a
   * DIFFERENT branch carries that branch's whole line, and pushing it would dump it into this one.
   */
  boolean resolutionCommitted(Remote remote, Path deployWorktree, String targetBranch) {
    boolean ahead =
        !"0"
            .equals(
                git.run(
                        deployWorktree,
                        List.of(
                            "git", "rev-list", "--count", remote.track(targetBranch) + "..HEAD"))
                    .expectSuccess("git rev-list count HEAD in " + deployWorktree)
                    .stdout()
                    .trim());
    return ahead
        && git.run(
                    deployWorktree,
                    List.of(
                        "git", "merge-base", "--is-ancestor", "HEAD^1", remote.track(targetBranch)))
                .exitCode()
            == 0;
  }

  boolean mergeInProgress(Path deployWorktree) {
    return git.run(deployWorktree, List.of("git", "rev-parse", "-q", "--verify", "MERGE_HEAD"))
            .exitCode()
        == 0;
  }

  public Path deployWorktreePath(Path projectPath, String sourceBranch) {
    return worktrees.deploy(projectPath, sourceBranch);
  }

  /** Whether a deploy worktree for this task is waiting in THIS repository. */
  public boolean hasDeployWorktree(Path projectPath, String sourceBranch) {
    return git.worktreeOwner(deployWorktreePath(projectPath, sourceBranch))
        .filter(owner -> Directories.sameDirectory(owner, projectPath))
        .isPresent();
  }
}
