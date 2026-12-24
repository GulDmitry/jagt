package dev.jagt.orchestrator.port.terminal;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import java.nio.file.Path;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** A task's windows on a session host: named, opened, revived, focused and closed. */
public interface TaskWindows {
  /** The session name to use, given whatever the human configured (blank included). */
  String sessionName(@Nullable String configured);

  /** Why the host cannot address a session by this name, empty where it can. */
  default Optional<String> unaddressable(String name) {
    return Optional.empty();
  }

  /**
   * Starts a task's agent in its own window, replacing any window of the same name; a blank model
   * or effort is the CLI's default.
   */
  void openTaskWindow(
      String session,
      String dedicatedTitle,
      String taskId,
      @Nullable String alias,
      Path worktreePath,
      LaunchMode mode,
      Rung rung);

  /**
   * Re-enters a task's window after the session behind it was lost — a killed session server, a
   * rebooted machine — keeping what that session knew where the runtime can. A human asking for a
   * restart gets {@link #openTaskWindow} instead.
   */
  void reviveTaskWindow(
      String session,
      String dedicatedTitle,
      String taskId,
      @Nullable String alias,
      Path worktreePath);

  /**
   * Shows the task's window live in a view holding only that project's tasks, where the host keeps
   * such views; the view closes with the project's last window ({@link #killTaskWindows}).
   */
  default void groupTaskWindow(String session, String taskId, String project) {}

  /**
   * Shows the task's status and whose move it is beside its window, where the host has a sidebar; a
   * task with no window shows nothing.
   */
  default void reportTaskState(String session, String taskId, String status, String move) {}

  /** Brings the task's window to whoever is attached; false when there is no such window. */
  boolean focusTaskWindow(String session, String dedicatedTitle, String taskId);

  /**
   * Closes every window a task owns, and answers how many there were; a throw when they cannot be
   * listed.
   */
  int killTaskWindows(String session, String taskId);
}
