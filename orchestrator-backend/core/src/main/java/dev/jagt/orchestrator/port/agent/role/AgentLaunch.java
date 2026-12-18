package dev.jagt.orchestrator.port.agent.role;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.assistant.CheckerReader;
import java.nio.file.Path;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** How a session of this CLI is started and re-entered. */
@FunctionalInterface
public interface AgentLaunch {

  /**
   * A bare shell command to run with {@code worktree} as its working directory, bootstrap prompt
   * inside it.
   */
  String launchCommand(Path worktree, LaunchMode mode);

  /**
   * The same, run by a named model. A runtime that cannot be told offers no {@code models()}, and a
   * configured model is refused at startup rather than ignored here.
   */
  default String launchCommand(Path worktree, LaunchMode mode, String model) {
    return launchCommand(worktree, mode);
  }

  /**
   * The same session started on a brief of its own rather than on the sub-agent bootstrap. A
   * runtime that cannot be told what to start on falls back to that bootstrap, which is wrong for a
   * session owning no task.
   */
  default String launchCommand(
      Path worktree, LaunchMode mode, String model, @Nullable String prompt) {
    return launchCommand(worktree, mode, model);
  }

  /**
   * The session started on {@code prompt} in {@code root}, a folder that is no worktree, allowed
   * the shell commands and the writes {@code reach} names; a runtime that cannot be told leaves
   * every call to the human's own answer.
   */
  default String workspaceCommand(
      Path root, String model, String prompt, CheckerReader.Workspace reach) {
    return launchCommand(root, LaunchMode.WORK, model, prompt);
  }

  /** A session on {@code rung}; a runtime that cannot be told its effort runs the model alone. */
  default String sessionCommand(Path worktree, LaunchMode mode, Rung rung) {
    return rung.model().isBlank()
        ? launchCommand(worktree, mode)
        : launchCommand(worktree, mode, rung.model());
  }

  /**
   * The command re-entering the session this worktree last held, for a window jagt revives on its
   * own rather than one a human restarted; the fresh {@link #launchCommand} where the runtime keeps
   * nothing to re-enter.
   */
  default String reviveCommand(Path worktree) {
    return launchCommand(worktree, LaunchMode.WORK);
  }

  /**
   * Restores, right before a session starts in {@code worktree}, what {@link
   * AgentProvisioning#provisionWorktree} wrote OUTSIDE it and another writer may since have undone.
   */
  default void beforeLaunch(Path worktree) {}

  /**
   * What typed first in this CLI's input makes the rest run as a shell line; EMPTY where it has no
   * such escape.
   */
  default Optional<String> shellEscape() {
    return Optional.empty();
  }
}
