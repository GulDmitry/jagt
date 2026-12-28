package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.terminal.CommandWindows;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import java.nio.file.Path;
import java.util.List;
import org.jspecify.annotations.Nullable;

public final class FakeTaskWindows implements TaskWindows, CommandWindows {

  @Override
  public String sessionName(@Nullable String configured) {
    return "fake";
  }

  @Override
  public void openTaskWindow(
      String session,
      String dedicatedTitle,
      String taskId,
      @Nullable String alias,
      Path worktreePath,
      LaunchMode mode,
      Rung rung) {}

  @Override
  public void reviveTaskWindow(
      String session,
      String dedicatedTitle,
      String taskId,
      @Nullable String alias,
      Path worktreePath) {}

  @Override
  public void openCommandWindow(
      String session, String dedicatedTitle, String name, List<String> command) {}

  @Override
  public void openShellWindow(
      String session, String dedicatedTitle, String name, Path cwd, String command) {}

  @Override
  public boolean focusTaskWindow(String session, String dedicatedTitle, String taskId) {
    return true;
  }

  @Override
  public int killTaskWindows(String session, String taskId) {
    return 0;
  }
}
