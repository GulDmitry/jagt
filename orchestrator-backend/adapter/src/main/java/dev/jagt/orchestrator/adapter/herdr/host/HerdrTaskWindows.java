package dev.jagt.orchestrator.adapter.herdr.host;

import dev.jagt.orchestrator.adapter.herdr.HerdrReads;
import dev.jagt.orchestrator.adapter.terminal.AgentWindowCommands;
import dev.jagt.orchestrator.adapter.terminal.SessionNames;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.OneLine;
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
  private final AgentWindowCommands commands;
  private final HerdrProjectViews views;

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
      Rung rung) {
    launch(
        session,
        dedicatedTitle,
        taskId,
        alias,
        worktreePath,
        commands.open(worktreePath, mode, rung));
  }

  @Override
  public void reviveTaskWindow(
      String session,
      String dedicatedTitle,
      String taskId,
      @Nullable String alias,
      Path worktreePath) {
    launch(session, dedicatedTitle, taskId, alias, worktreePath, commands.revive(worktreePath));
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
  public void groupTaskWindow(String session, String taskId, String project) {
    synchronized (sessions.lock()) {
      try {
        views.show(session, taskId, project);
      } catch (IllegalStateException failed) {
        log.atWarn()
            .setMessage("project view failed")
            .addKeyValue("task", taskId)
            .addKeyValue("project", project)
            .addKeyValue("cause", OneLine.clipped(Causes.of(failed)))
            .addKeyValue("effect", "the task runs without a project view")
            .setCause(failed)
            .log();
      }
    }
  }

  @Override
  public void reportTaskState(String session, String taskId, String status, String move) {
    synchronized (sessions.lock()) {
      try {
        sessions
            .find(session, taskId)
            .ifPresent(window -> sessions.windows().report(session, window, status, move));
      } catch (IllegalStateException failed) {
        log.atWarn()
            .setMessage("task state report failed")
            .addKeyValue("task", taskId)
            .addKeyValue("cause", OneLine.clipped(Causes.of(failed)))
            .addKeyValue("effect", "the sidebar keeps the last state")
            .setCause(failed)
            .log();
      }
    }
  }

  @Override
  public int killTaskWindows(String session, String taskId) {
    synchronized (sessions.lock()) {
      int closed = sessions.closeWindows(session, taskId);
      views.hide(session, taskId);
      return closed;
    }
  }

  private void launch(
      String session,
      String dedicatedTitle,
      String taskId,
      @Nullable String alias,
      Path worktreePath,
      String command) {
    commands.prepare(worktreePath);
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
