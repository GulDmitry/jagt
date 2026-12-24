package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.launch.TaskName;
import dev.jagt.orchestrator.task.plan.PartRun;
import dev.jagt.orchestrator.task.usage.ModelTier;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * The window an agent session lives in: its name, what it shows, what is typed into it, its tab.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AgentWindows {

  /** The one line jagt types into a session; whatever else arrives there is the human's. */
  public static final String NUDGE =
      "task_context.md changed — re-read it now and follow the new instructions.";

  private final ConfigService configService;
  private final StateService stateService;
  private final TaskWindows taskWindows;
  private final WindowScreen windowScreen;
  private final SessionLaunch launch;

  /**
   * Never pruned: a lock dropped while a writer holds it lets a second writer in, and an entry
   * costs bytes.
   */
  private final ConcurrentMap<String, Object> contextLocks = new ConcurrentHashMap<>();

  /**
   * One monitor per task id, so writes of one task's context file serialise while different tasks
   * never wait on each other.
   */
  Object contextLock(String taskId) {
    return contextLocks.computeIfAbsent(taskId, _ -> new Object());
  }

  String session(String taskId) {
    return sessionIn(configService.load(), taskId);
  }

  /** Reserving the viewer is the default: one placed by hand should survive task cycles. */
  Optional<String> viewerToClose() {
    ConfigFile config = configService.load();
    if (!stateService.tasks().isEmpty() || config.viewer().keepViewerOrDefault()) {
      return Optional.empty();
    }
    return Optional.of(taskWindows.sessionName(config.viewer().session()));
  }

  Duration draftPoll() {
    return configService.load().agent().draftPollOrDefault();
  }

  int kill(String taskId) {
    int parts =
        stateService
            .task(taskId)
            .map(task ->
                task.gate().parts().stream()
                    .mapToInt(part ->
                        taskWindows.killTaskWindows(session(taskId), part.windowKey(taskId)))
                    .sum())
            .orElse(0);
    return parts + taskWindows.killTaskWindows(session(taskId), taskId);
  }

  void revive(String session, String taskId, @Nullable String alias, Path worktreePath) {
    String viewer = taskWindows.sessionName(configService.load().viewer().session());
    taskWindows.reviveTaskWindow(session, viewer, taskId, alias, worktreePath);
    stateService
        .task(taskId)
        .map(TaskState::project)
        .ifPresent(project -> taskWindows.groupTaskWindow(session, taskId, project));
  }

  String focus(String session, String taskId) {
    String viewer = taskWindows.sessionName(configService.load().viewer().session());
    taskWindows.focusTaskWindow(session, viewer, taskId);
    return viewer;
  }

  boolean running(String session, String taskId) {
    return windowScreen.taskWindowState(session, taskId) == WindowScreen.WindowState.AGENT_RUNNING;
  }

  /**
   * {@code at} is the tier a stop moved the session to; without one it starts on its own model.
   * {@code windowKey} is the task's id, or {@link PartRun#windowKey} for the window of one part.
   */
  String openTab(
      String taskId,
      String windowKey,
      @Nullable String alias,
      Path worktreePath,
      LaunchMode mode,
      @Nullable ModelTier at) {
    Rung rung = launch.prepare(taskId, worktreePath, at);
    ConfigFile config = configService.load();
    String session = sessionIn(config, taskId);
    taskWindows.openTaskWindow(
        session,
        taskWindows.sessionName(config.viewer().session()),
        windowKey,
        alias,
        worktreePath,
        mode,
        rung);
    stateService
        .task(taskId)
        .map(TaskState::project)
        .ifPresent(project -> taskWindows.groupTaskWindow(session, windowKey, project));
    return session;
  }

  private String sessionIn(ConfigFile config, String taskId) {
    String base = taskWindows.sessionName(config.viewer().session());
    return config.viewer().sharedView() ? base : base + "-" + TaskName.slug(taskId);
  }
}
