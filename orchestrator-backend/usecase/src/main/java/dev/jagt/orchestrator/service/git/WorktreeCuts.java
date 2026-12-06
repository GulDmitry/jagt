package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Cuts a branch into a worktree: clears what a prior run left and drops the inherited upstream. */
@Component
@RequiredArgsConstructor
@Slf4j
public class WorktreeCuts {

  private final GitCommands git;
  private final WorktreeRemoval removal;

  void fetchAndClearStale(Remote remote, Path projectPath, Path worktreePath) {
    git.fetchPruning(remote, projectPath).expectSuccess("git fetch in " + projectPath);
    // An unregistered worktree whose directory is still on disk makes `git worktree add` fail.
    if (Files.exists(worktreePath)) {
      log.atWarn()
          .setMessage("stale worktree directory cleared")
          .addKeyValue("path", worktreePath)
          .addKeyValue("cause", "directory present")
          .log();
      removal.clearWorktreePath(projectPath, worktreePath);
    }
  }

  void cutFrom(Path projectPath, Path worktreePath, String branch, String base) {
    git.run(
            projectPath,
            List.of("git", "worktree", "add", "-b", branch, worktreePath.toString(), base))
        .expectSuccess("git worktree add " + worktreePath);
    detachUpstream(projectPath, branch);
  }

  /**
   * A new branch inherits the base as upstream, so a bare {@code git push} from an agent would
   * target the release branch. Without an upstream it errors instead.
   */
  void detachUpstream(Path projectPath, String branch) {
    git.run(projectPath, List.of("git", "branch", "--unset-upstream", branch));
  }
}
