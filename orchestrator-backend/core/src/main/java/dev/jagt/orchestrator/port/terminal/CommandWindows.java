package dev.jagt.orchestrator.port.terminal;

import java.nio.file.Path;
import java.util.List;

/** A session host's windows that run a command rather than an agent. */
public interface CommandWindows {
  /**
   * Runs {@code command} as the process of a window named {@code name}, replacing one of that name,
   * without changing the window the human looks at.
   */
  void openCommandWindow(String session, String dedicatedTitle, String name, List<String> command);

  /**
   * Runs the shell line {@code command} in {@code cwd} as the process of a window named {@code
   * name}, replacing one of that name, without changing the window the human looks at.
   */
  void openShellWindow(
      String session, String dedicatedTitle, String name, Path cwd, String command);
}
