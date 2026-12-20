package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.port.worktree.WorktreeContainers;
import dev.jagt.orchestrator.port.worktree.WorktreeProcesses;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.FileSystemUtils;

/** Takes a checkout and its leftovers off the disk and out of git's registry. */
@Component
@RequiredArgsConstructor
@Slf4j
public class WorktreeRemoval {

  private final GitCommands git;
  private final WorktreeProcesses worktreeProcesses;
  private final WorktreeContainers containers;

  public void reap(Path worktree) {
    worktreeProcesses.reap(worktree);
  }

  void stopContainers(Path worktree) {
    containers.stop(worktree);
  }

  /**
   * A path a prior run left behind makes `git worktree add` fail, so registration and the directory
   * both go.
   */
  void clearWorktreePath(Path projectPath, Path temp) {
    git.run(projectPath, List.of("git", "worktree", "remove", "--force", temp.toString()));
    git.run(projectPath, List.of("git", "worktree", "prune"));
    forceDeleteDir(temp);
  }

  /** Best-effort: the checkout is scaffolding, not state. */
  void removeWorktree(Path projectPath, Path worktree) {
    git.run(projectPath, List.of("git", "worktree", "remove", "--force", worktree.toString()));
    git.run(projectPath, List.of("git", "worktree", "prune"));
  }

  /** Best-effort: the checkout and its branch are scaffolding, not state. */
  void removeWorktreeAndBranch(Path projectPath, Path worktree, String branch) {
    removeWorktree(projectPath, worktree);
    git.run(projectPath, List.of("git", "branch", "-D", branch));
  }

  /**
   * A process rooted in the directory can keep recreating files, so every pass kills it before
   * deleting.
   */
  void forceDeleteDir(Path dir) {
    for (int attempt = 0; attempt < 4 && Files.exists(dir); attempt++) {
      worktreeProcesses.reap(dir);
      try {
        FileSystemUtils.deleteRecursively(dir);
      } catch (IOException e) {
        log.atWarn()
            .setMessage("directory delete failed")
            .addKeyValue("path", dir)
            .addKeyValue("attempt", attempt + 1)
            .addKeyValue("cause", e.toString())
            .log();
      }
    }
    if (Files.exists(dir)) {
      log.atWarn()
          .setMessage("directory still present after delete")
          .addKeyValue("path", dir)
          .addKeyValue("cause", "a live process repopulates it")
          .log();
    }
  }
}
