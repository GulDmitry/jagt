package dev.jagt.orchestrator.adapter.tmux.host;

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
@ConditionalOnProperty(
    name = "orchestrator.multiplexer",
    havingValue = "tmux",
    matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class TmuxTaskWindows implements TaskWindows {

  private final TmuxSessions sessions;
  private final TmuxOpening opening;
  private final AgentLaunch agentRuntime;

  @Override
  public String sessionName(@Nullable String configured) {
    return SessionNames.resolve(configured);
  }

  @Override
  public Optional<String> unaddressable(String name) {
    return reserved(name);
  }

  static Optional<String> reserved(String name) {
    return name.chars().anyMatch(c -> c == ':' || c == '.')
        ? Optional.of("contains ':' or '.', which tmux reserves")
        : Optional.empty();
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
      Optional<String> window = sessions.find(session, taskId);
      if (window.isEmpty()) {
        return false;
      }
      opening.select(window.get());
      opening.ensureViewer(session, dedicatedTitle);
      return true;
    }
  }

  @Override
  public int killTaskWindows(String session, String taskId) {
    synchronized (sessions.lock()) {
      return opening.closeWindows(session, taskId);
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
      String windowId =
          opening.openReplaced(session, dedicatedTitle, taskId, worktreePath, command);
      log.atInfo()
          .setMessage("task window opened")
          .addKeyValue("task", taskId)
          .addKeyValue("window", windowId)
          .log();
      if (alias != null && !alias.isBlank()) {
        sessions
            .processes()
            .run(
                null,
                TmuxSessions.TIMEOUT,
                sessions.tmux("set-option", "-w", "-t", windowId, "@jagt_alias", alias));
      }
      opening.ensureViewer(session, dedicatedTitle);
    }
  }
}
