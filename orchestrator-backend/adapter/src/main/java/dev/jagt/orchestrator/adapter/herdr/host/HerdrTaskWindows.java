package dev.jagt.orchestrator.adapter.herdr.host;

import dev.jagt.orchestrator.adapter.herdr.HerdrReads;
import dev.jagt.orchestrator.adapter.terminal.SessionNames;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import java.nio.file.Path;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "orchestrator.multiplexer", havingValue = "herdr")
@RequiredArgsConstructor
@Slf4j
public class HerdrTaskWindows implements TaskWindows {

  private final HerdrSessions sessions;
  private final AgentLaunch agentRuntime;

  @Override
  public String sessionName(@Nullable String configured) {
    return SessionNames.resolve(configured);
  }

  @Override
  public void openTaskWindow(
      String session,
      String dedicatedTitle,
      String taskId,
      @Nullable String alias,
      Path worktreePath,
      LaunchMode mode,
      String model) {
    launch(
        session,
        dedicatedTitle,
        taskId,
        alias,
        worktreePath,
        model.isBlank()
            ? agentRuntime.launchCommand(worktreePath, mode)
            : agentRuntime.launchCommand(worktreePath, mode, model));
  }

  @Override
  public void reviveTaskWindow(
      String session,
      String dedicatedTitle,
      String taskId,
      @Nullable String alias,
      Path worktreePath) {
    launch(
        session,
        dedicatedTitle,
        taskId,
        alias,
        worktreePath,
        agentRuntime.reviveCommand(worktreePath));
  }

  @Override
  public boolean focusTaskWindow(String session, String dedicatedTitle, String taskId) {
    synchronized (sessions.lock()) {
      Optional<HerdrReads.Window> window = sessions.find(session, taskId);
      if (window.isEmpty()) {
        return false;
      }
      sessions.windows().focus(session, window.get());
      sessions.windows().ensureViewer(session, dedicatedTitle, sessions.environment().viewerDir());
      return true;
    }
  }

  @Override
  public int killTaskWindows(String session, String taskId) {
    synchronized (sessions.lock()) {
      return sessions.closeWindows(session, taskId);
    }
  }

  private void launch(
      String session,
      String dedicatedTitle,
      String taskId,
      @Nullable String alias,
      Path worktreePath,
      String command) {
    agentRuntime.beforeLaunch(worktreePath);
    synchronized (sessions.lock()) {
      HerdrReads.Window window =
          sessions.openReplaced(session, dedicatedTitle, taskId, worktreePath, command);
      log.atInfo()
          .setMessage("task window opened")
          .addKeyValue("task", taskId)
          .addKeyValue("window", window.tabId())
          .log();
      if (alias != null && !alias.isBlank()) {
        sessions.windows().label(session, window, alias);
      }
      sessions.windows().ensureViewer(session, dedicatedTitle, sessions.environment().viewerDir());
    }
  }
}
