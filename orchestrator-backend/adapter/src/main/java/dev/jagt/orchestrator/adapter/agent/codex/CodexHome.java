package dev.jagt.orchestrator.adapter.agent.codex;

import java.nio.file.Path;

/**
 * {@code $CODEX_HOME} points at a jagt-owned directory inside the worktree, so the human's {@code
 * ~/.codex} is neither read nor modified. Not the worktree's own {@code .codex/}: Codex reads a
 * project config layer from there, and writing over a tracked file is a change.
 */
final class CodexHome {

  private static final String DIR = ".jagt/codex";

  private CodexHome() {}

  static Path of(Path worktree) {
    return worktree.resolve(DIR);
  }
}
