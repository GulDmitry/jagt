package dev.jagt.orchestrator.adapter.agent.trust;

import java.io.IOException;
import java.nio.file.Path;

final class WorktreeKey {

  private WorktreeKey() {}

  /**
   * Claude keys the entry by the resolved working directory, which no symlink survives; a worktree
   * already deleted must still answer the same key, so its surviving parent resolves it.
   */
  static String of(Path worktree) {
    try {
      return worktree.toRealPath().toString();
    } catch (IOException _) {
      Path parent = worktree.getParent();
      if (parent == null) {
        return worktree.toString();
      }
      try {
        return parent.toRealPath().resolve(worktree.getFileName()).toString();
      } catch (IOException _) {
        return worktree.toString();
      }
    }
  }
}
