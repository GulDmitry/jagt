package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Continues a branch a worktree is cut for again, or cuts the first one from the request's branch.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class WorktreeResumption {

  private final GitCommands git;
  private final CheckoutFreeing freeing;
  private final BranchSync sync;
  private final WorktreeCuts cuts;
  private final WorktreeRemoval removal;

  void resumeExisting(
      Remote remote, Path projectPath, Path worktreePath, String branch, String base) {
    Runnable restore = freeing.freeCheckout(projectPath, branch);
    CheckoutFreeing.run(
        restore, () -> resumeSteps(remote, projectPath, worktreePath, branch, base));
  }

  private void resumeSteps(
      Remote remote, Path projectPath, Path worktreePath, String branch, String base) {
    BranchSync.Counts counts = sync.countsAgainst(remote, projectPath, branch);
    git.run(projectPath, List.of("git", "worktree", "add", worktreePath.toString(), branch))
        .expectSuccess("git worktree add (resume) " + worktreePath);
    CheckoutFreeing.run(
        () -> removal.clearWorktreePath(projectPath, worktreePath),
        () -> {
          cuts.detachUpstream(projectPath, branch);
          sync.fastForward(worktreePath, remote, branch, counts.behind());
          // A branch holding commits origin has never seen is not jagt's to publish.
          if (counts.tracked() && counts.ahead() == 0) {
            sync.rebaseOntoTarget(remote, worktreePath, branch, base);
          }
        });
  }

  void cutNew(
      Remote remote,
      Path projectPath,
      Path worktreePath,
      String branch,
      String base,
      BranchStrategy strategy) {
    boolean resume = strategy == BranchStrategy.RESUME;
    cuts.cutFrom(
        projectPath,
        worktreePath,
        branch,
        resume ? sync.resumeBase(remote, projectPath, branch, base) : base);
    if (resume) {
      CheckoutFreeing.run(
          () -> removal.removeWorktreeAndBranch(projectPath, worktreePath, branch),
          () -> sync.rebaseOntoTarget(remote, worktreePath, branch, base));
    }
  }
}
