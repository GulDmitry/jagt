package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;

/** Which task a caller's working directory belongs to. */
final class WorktreeHolders {

  private WorktreeHolders() {}

  static Optional<Map.Entry<String, TaskState>> of(Map<String, TaskState> tasks, String cwd) {
    // Resolving every worktree on disk costs a walk per path; most callers match without it.
    return holder(tasks, lexical(Path.of(cwd)), WorktreeHolders::lexical)
        .or(() -> holder(tasks, canonical(Path.of(cwd)), WorktreeHolders::canonical));
  }

  private static Optional<Map.Entry<String, TaskState>> holder(
      Map<String, TaskState> tasks, Path callerPath, UnaryOperator<Path> resolve) {
    return tasks.entrySet().stream()
        .filter(
            e -> e.getValue().repos().stream().anyMatch(repo -> holds(repo, callerPath, resolve)))
        .findFirst();
  }

  private static boolean holds(TaskRepo repo, Path callerPath, UnaryOperator<Path> resolve) {
    if (repo.worktreePath() == null || repo.worktreePath().isBlank()) {
      return false;
    }
    return callerPath.startsWith(resolve.apply(Path.of(repo.worktreePath())));
  }

  private static Path lexical(Path path) {
    return path.toAbsolutePath().normalize();
  }

  /**
   * A caller may report the physical path (symlinks resolved, e.g. /private/tmp) where configured
   * paths are logical (/tmp) — compare physical to physical.
   */
  private static Path canonical(Path path) {
    try {
      return path.toRealPath();
    } catch (IOException _) {
      return path.toAbsolutePath().normalize();
    }
  }
}
