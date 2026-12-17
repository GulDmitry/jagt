package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Creates the worktree of a task: fresh, recreated or resumed. */
@Component
@RequiredArgsConstructor
@Slf4j
public class WorktreeCreation {

  private final GitCommands git;
  private final BranchQueries queries;
  private final CheckoutFreeing freeing;
  private final WorktreeCuts cuts;
  private final WorktreeResumption resumption;

  public void createWorktree(
      Path projectPath,
      Path worktreePath,
      String branch,
      String baseBranch,
      BranchStrategy strategy) {
    // The REMOTE-TRACKING ref, always: a fetch refreshes <remote>/<base> but never fast-forwards a
    // checkout-less local branch, so cutting from a local `main` inherits stale history.
    Remote remote = git.remote(projectPath);
    String base = remote.track(remote.branchOf(baseBranch));
    git.locked(
        projectPath,
        () -> createOrContinue(remote, projectPath, worktreePath, branch, base, strategy));
  }

  private void createOrContinue(
      Remote remote,
      Path projectPath,
      Path worktreePath,
      String branch,
      String base,
      BranchStrategy strategy) {
    cuts.fetchAndClearStale(remote, projectPath, worktreePath);
    if (!queries.branchPresent(projectPath, branch)) {
      resumption.cutNew(remote, projectPath, worktreePath, branch, base, strategy);
      return;
    }
    switch (strategy) {
      // A reopened ticket after a squash merge looks "unmerged" to git, and an aborted task
      // may
      // hold unpushed work, so deleting silently is never safe.
      case FRESH ->
          throw new IllegalArgumentException(
              "Branch '"
                  + branch
                  + "' already exists (previous run of this ticket). Decide what to do and"
                  + " retry with branchStrategy: 'recreate' (old work merged/obsolete ->"
                  + " delete branch, start fresh from "
                  + base
                  + ") or 'resume' (continue the existing branch and its commits).");
      case RECREATE -> recreate(projectPath, worktreePath, branch, base);
      default -> resumption.resumeExisting(remote, projectPath, worktreePath, branch, base);
    }
  }

  private void recreate(Path projectPath, Path worktreePath, String branch, String base) {
    // The restore guards everything that follows: a `worktree add` failing afterwards
    // would leave the repository detached with the branch it was on already gone.
    Runnable restore = freeing.freeCheckout(projectPath, branch);
    CheckoutFreeing.run(
        restore,
        () -> {
          git.run(projectPath, List.of("git", "branch", "-D", branch))
              .expectSuccess("git branch -D " + branch);
          cuts.cutFrom(projectPath, worktreePath, branch, base);
        });
  }
}
