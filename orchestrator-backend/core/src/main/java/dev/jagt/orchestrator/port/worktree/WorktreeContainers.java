package dev.jagt.orchestrator.port.worktree;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Whatever container stack was started from inside a directory jagt is about to delete, which keeps
 * running and holding its volumes once the directory is gone. Best-effort by contract: a host that
 * cannot answer must never stop a worktree from being removed.
 */
public interface WorktreeContainers {

  /** What a process started in the worktree needs so its stack is the task's own, never shared. */
  Map<String, String> environment(Path worktree);

  /**
   * Writes, into the worktree, the commands to put first on a session's PATH, which run a stack as
   * the one {@link #writeStackName} wrote for the worktree they run in; empty when the host has
   * none.
   */
  Optional<Path> installCommands(Path worktree);

  /** Writes the name of the worktree's stack into it, for the commands to read. */
  void writeStackName(Path worktree);

  /** Takes the worktree's stacks down with their volumes, before its directory is deleted. */
  void stop(Path worktree);

  /** Stops the worktree's stacks and keeps their volumes, so the next check starts them again. */
  void suspend(Path worktree);

  /**
   * The command line that starts a stack and waits until it is up; empty where the host has none.
   */
  Optional<String> startCommand();

  /** Whether {@code words}, a program and its arguments, start a stack. */
  boolean starts(List<String> words);

  /** Whether {@code words} run a program inside a stack that is already up. */
  boolean enters(List<String> words);

  /** Whether a failed run's output says the container runtime itself is not running. */
  boolean runtimeDown(String output);
}
