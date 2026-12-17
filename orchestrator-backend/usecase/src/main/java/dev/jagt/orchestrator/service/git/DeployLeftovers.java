package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.service.worktree.WorktreeNoise;
import dev.jagt.orchestrator.task.repo.Remote;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** A deploy worktree a previous deploy left behind: settled, cut for a fix, or thrown away. */
@Component
@RequiredArgsConstructor
@Slf4j
public class DeployLeftovers {

  private final GitCommands git;
  private final DeployState state;
  private final WorktreeRemoval removal;

  /**
   * Cuts the deploy worktree from the deploy branch as it stands, where a fix of what already
   * landed is made and finished by the next deploy; work waiting in a leftover one is kept.
   */
  public void openFixWorktree(Path projectPath, String sourceBranch, String targetBranch) {
    Remote remote = git.remote(projectPath);
    git.locked(projectPath, () -> cutFixWorktree(remote, projectPath, sourceBranch, targetBranch));
  }

  private void cutFixWorktree(
      Remote remote, Path projectPath, String sourceBranch, String targetBranch) {
    Path deployWorktree = state.deployWorktreePath(projectPath, sourceBranch);
    String deployBranch = TaskBranches.deploy(sourceBranch);
    git.fetchPruning(remote, projectPath).expectSuccess("git fetch in " + projectPath);
    if (Files.isDirectory(deployWorktree)
        && settleLeftover(
            remote, projectPath, deployWorktree, deployBranch, sourceBranch, targetBranch)) {
      return;
    }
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
        .expectSuccess("git worktree add (deploy fix) " + targetBranch);
  }

  /**
   * Whether human work waits in the leftover worktree; otherwise it is cleared, or refused when not
   * this repository's.
   */
  boolean settleLeftover(
      Remote remote,
      Path projectPath,
      Path deployWorktree,
      String deployBranch,
      String sourceBranch,
      String targetBranch) {
    if (state.hasDeployWorktree(projectPath, sourceBranch)) {
      if (state.humanWorkWaiting(remote, deployWorktree, targetBranch)) {
        return true;
      }
      discardDeployWorktree(remote, projectPath, deployWorktree, deployBranch, targetBranch);
    } else if (git.worktreeOwner(deployWorktree).isPresent()) {
      throw new ForeignDeployWorktreeException(deployWorktree, projectPath);
    } else {
      requireOnlyEditorResidue(deployWorktree);
    }
    return false;
  }

  private void discardDeployWorktree(
      Remote remote,
      Path projectPath,
      Path deployWorktree,
      String deployBranch,
      String targetBranch) {
    log.atInfo()
        .setMessage("deploy worktree discarded")
        .addKeyValue("worktree", deployWorktree)
        .addKeyValue("cause", "no resolution staged, committed or part done in it")
        .addKeyValue("effect", "merged again from " + remote.track(targetBranch))
        .log();
    removal.removeWorktreeAndBranch(projectPath, deployWorktree, deployBranch);
  }

  /**
   * Throws away the deploy this repository has waiting, a conflicted merge included; none of it was
   * pushed.
   */
  public void discardDeploy(Path projectPath, String sourceBranch) {
    git.locked(projectPath, () -> discardWaitingDeploy(projectPath, sourceBranch));
  }

  private void discardWaitingDeploy(Path projectPath, String sourceBranch) {
    if (!state.hasDeployWorktree(projectPath, sourceBranch)) {
      return;
    }
    Path deployWorktree = state.deployWorktreePath(projectPath, sourceBranch);
    log.atInfo()
        .setMessage("deploy worktree discarded")
        .addKeyValue("worktree", deployWorktree)
        .addKeyValue("cause", "the deploy was reverted")
        .log();
    removal.removeWorktreeAndBranch(projectPath, deployWorktree, TaskBranches.deploy(sourceBranch));
  }

  /**
   * A path that is no checkout cannot be another repository's conflict: it is jagt's own leftover,
   * an editor having written its project files back into a directory git had emptied. The deploy
   * goes on and the path is cleared before the add; anything else found there is left untouched and
   * named.
   */
  private void requireOnlyEditorResidue(Path path) {
    List<String> kept;
    try (var entries = Files.list(path)) {
      kept =
          entries
              .map(entry -> entry.getFileName().toString())
              .filter(name -> !WorktreeNoise.isResidue(name))
              .sorted()
              .toList();
    } catch (IOException e) {
      throw new UncheckedIOException("Could not read the deploy worktree path " + path, e);
    }
    if (!kept.isEmpty()) {
      throw new StaleDeployPathException(path, kept);
    }
  }
}
