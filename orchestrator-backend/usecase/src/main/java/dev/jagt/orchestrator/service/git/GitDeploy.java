package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** The only write to a shared branch that lands work: a deploy's merge. */
@Service
@RequiredArgsConstructor
public class GitDeploy {

  private static final String NONE_AHEAD = "0";

  private final GitCommands git;
  private final DeployState state;
  private final DeployLeftovers leftovers;
  private final WorktreeConflicts conflicts;
  private final WorktreeRemoval removal;

  /**
   * Merges the task branch into the deploy branch and pushes, in a worktree cut from {@code
   * origin/<target>} so the task branch is NEVER modified. A conflict LEAVES that worktree with its
   * markers instead of aborting; the next call finishes a resolution waiting there, and otherwise
   * merges again against the target as it is then.
   */
  public String mergeIntoAndPush(Path projectPath, String sourceBranch, String targetBranch) {
    Remote remote = git.remote(projectPath);
    return git.locked(
        projectPath, () -> mergeInDeployWorktree(remote, projectPath, sourceBranch, targetBranch));
  }

  private String mergeInDeployWorktree(
      Remote remote, Path projectPath, String sourceBranch, String targetBranch) {
    Path deployWorktree = state.deployWorktreePath(projectPath, sourceBranch);
    String deployBranch = TaskBranches.deploy(sourceBranch);
    git.fetchPruning(remote, projectPath).expectSuccess("git fetch in " + projectPath);
    if (Files.isDirectory(deployWorktree)
        && leftovers.settleLeftover(
            remote, projectPath, deployWorktree, deployBranch, sourceBranch, targetBranch)) {
      return finishDeploy(
          remote, projectPath, deployWorktree, deployBranch, sourceBranch, targetBranch);
    }
    // Deploy is decoupled from review state: its ONLY precondition is work that was SHIPPED.
    // What it
    // merges is the remote branch, which is what the request shows — a session may push HEAD
    // under the
    // task's name from a local branch named otherwise, leaving that local ref moved by
    // nobody.
    String source = remote.track(sourceBranch);
    requireWorkToDeploy(remote, projectPath, source, sourceBranch, targetBranch);
    // A registration outlives a directory deleted by hand, and the add then refuses the
    // branch as
    // still checked out.
    removal.clearWorktreePath(projectPath, deployWorktree);
    git.run(
            projectPath,
            List.of(
                "git",
                "worktree",
                "add",
                "-B",
                deployBranch,
                deployWorktree.toString(),
                remote.track(targetBranch)))
        .expectSuccess("git worktree add (deploy) " + targetBranch);
    // The message is explicit because git's default would name the throwaway branch, not the
    // target.
    // --no-ff ALWAYS: that one merge commit is what `revert` undoes; a fast-forward leaves
    // them loose.
    var merge =
        git.run(
            deployWorktree,
            List.of(
                "git",
                "merge",
                "--no-ff",
                "--no-edit",
                "-m",
                "Merge branch '" + sourceBranch + "' into " + targetBranch,
                source));
    if (merge.exitCode() != 0) {
      throw mergeFailure(
          projectPath,
          deployWorktree,
          deployBranch,
          sourceBranch,
          targetBranch,
          merge.stderr().isBlank() ? merge.stdout() : merge.stderr());
    }
    return pushAndRemoveDeploy(
        remote, projectPath, deployWorktree, deployBranch, sourceBranch, targetBranch);
  }

  private void requireWorkToDeploy(
      Remote remote, Path projectPath, String source, String sourceBranch, String targetBranch) {
    if (git.run(projectPath, List.of("git", "rev-parse", "--verify", "--quiet", source)).exitCode()
        != 0) {
      throw new NothingToDeployException(
          "Nothing to deploy: branch '"
              + sourceBranch
              + "' was never "
              + (remote.local() ? "committed" : "pushed")
              + " — ship it first.");
    }
    String ahead =
        git.run(
                projectPath,
                List.of("git", "rev-list", "--count", remote.track(targetBranch) + ".." + source))
            .expectSuccess("git rev-list count " + source)
            .stdout()
            .trim();
    if (NONE_AHEAD.equals(ahead)) {
      throw new NothingToDeployException(sourceBranch, targetBranch);
    }
  }

  private RuntimeException mergeFailure(
      Path projectPath,
      Path deployWorktree,
      String deployBranch,
      String sourceBranch,
      String targetBranch,
      String details) {
    // Only UNMERGED PATHS mean a conflict. git also exits non-zero for a missing committer identity
    // or a refusing hook, and calling those a conflict leaves a worktree the next deploy pushes.
    if (conflicts.unmergedPaths(deployWorktree).isBlank()) {
      removal.removeWorktreeAndBranch(projectPath, deployWorktree, deployBranch);
      return new PortFailure(
          "Could not merge "
              + sourceBranch
              + " into "
              + targetBranch
              + " — nothing was pushed and no conflict is waiting for you; git said: "
              + details);
    }
    return new MergeConflictException(sourceBranch, targetBranch, details, deployWorktree);
  }

  private String finishDeploy(
      Remote remote,
      Path projectPath,
      Path deployWorktree,
      String deployBranch,
      String sourceBranch,
      String targetBranch) {
    String unmerged = conflicts.unmergedPaths(deployWorktree);
    if (!unmerged.isBlank()) {
      throw new MergeConflictException(
          sourceBranch,
          targetBranch,
          "still unresolved (git add them):\n" + unmerged,
          deployWorktree);
    }
    if (state.mergeInProgress(deployWorktree)) {
      git.run(deployWorktree, List.of("git", "commit", "--no-edit"))
          .expectSuccess("git commit (deploy resolution) " + deployWorktree);
    } else if (state.stagedFix(deployWorktree)) {
      git.run(
              deployWorktree,
              List.of(
                  "git", "commit", "-m", "Fix " + targetBranch + " after merging " + sourceBranch))
          .expectSuccess("git commit (deploy fix) " + deployWorktree);
    }
    return pushAndRemoveDeploy(
        remote, projectPath, deployWorktree, deployBranch, sourceBranch, targetBranch);
  }

  /**
   * KEEPS the worktree on a rejected push (the target moved under the merge) so the resolution
   * isn't lost. Returns the pushed merge commit — what `revert` undoes, and knowable only before
   * the worktree is gone.
   */
  private String pushAndRemoveDeploy(
      Remote remote,
      Path projectPath,
      Path deployWorktree,
      String deployBranch,
      String sourceBranch,
      String targetBranch) {
    var push = git.publish(remote, deployWorktree, targetBranch);
    if (push.exitCode() != 0) {
      if (nothingLeftToPush(remote, deployWorktree, targetBranch)) {
        removal.removeWorktreeAndBranch(projectPath, deployWorktree, deployBranch);
        throw new NothingToDeployException(
            "Nothing left to push: what the deploy worktree held is"
                + " already on "
                + targetBranch
                + ", which has moved on since. That worktree is gone —"
                + " deploy again if '"
                + sourceBranch
                + "' still holds work "
                + targetBranch
                + " lacks.");
      }
      String d = push.stderr().isBlank() ? push.stdout() : push.stderr();
      throw new PortFailure(
          "Deploy push to "
              + targetBranch
              + " was rejected: it moved while the deploy was made. The deploy worktree "
              + deployWorktree
              + " is kept; `hand-off` on the task gives the session `git merge "
              + remote.track(targetBranch)
              + "` to run in it, then deploy again. Details: "
              + d);
    }
    String merged =
        git.run(deployWorktree, List.of("git", "rev-parse", "HEAD"))
            .expectSuccess("git rev-parse HEAD in " + deployWorktree)
            .stdout()
            .trim();
    removal.removeWorktreeAndBranch(projectPath, deployWorktree, deployBranch);
    return merged;
  }

  /**
   * Whether the worktree holds nothing the target lacks. The merge is NOT claimed as this task's:
   * the commit reached here may be the target tip the worktree was cut from.
   */
  private boolean nothingLeftToPush(Remote remote, Path deployWorktree, String targetBranch) {
    boolean fetched = git.fetchBranch(remote, deployWorktree, targetBranch).exitCode() == 0;
    return fetched
        && git.run(
                    deployWorktree,
                    List.of(
                        "git", "merge-base", "--is-ancestor", "HEAD", remote.track(targetBranch)))
                .exitCode()
            == 0;
  }

  /**
   * Whether the commit pushed to the deploy branch is a fix on top of it rather than a deploy
   * merge.
   */
  public boolean isFix(Path projectPath, String commit) {
    return git.run(projectPath, List.of("git", "rev-list", "--parents", "-n", "1", commit))
            .expectSuccess("git rev-list --parents " + commit)
            .stdout()
            .trim()
            .split("\\s+")
            .length
        < 3;
  }
}
