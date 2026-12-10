package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.reach.SessionVet;
import dev.jagt.orchestrator.service.session.AgentRoles;
import dev.jagt.orchestrator.service.worktree.FileIo;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.launch.TaskName;
import dev.jagt.orchestrator.task.plan.Artifact;
import dev.jagt.orchestrator.task.usage.ModelTier;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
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
  private final AgentRuntime runtime;
  private final AgentRoles roles;
  private final SessionVet credentials;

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

  String viewerTitle() {
    return taskWindows.sessionName(configService.load().viewer().session());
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

  boolean cold(TaskState task) {
    return SessionPhase.cold(
        task.work().session(),
        roles.transcript(),
        configService.load().agent().cacheLifetimeOrDefault());
  }

  boolean running(String session, String taskId) {
    return windowScreen.taskWindowState(session, taskId) == WindowScreen.WindowState.AGENT_RUNNING;
  }

  /** {@code at} is the tier a stop moved the session to; without one it starts on its own model. */
  String openTab(
      String taskId,
      @Nullable String alias,
      Path worktreePath,
      LaunchMode mode,
      @Nullable ModelTier at) {
    String failing = stateService.task(taskId).map(credentials::vet).orElse(null);
    if (failing != null) {
      throw Refusal.byState("no session starts: " + failing);
    }
    ConfigFile config = configService.load();
    String own = modelFor(worktreePath, config);
    ModelTier tier = at == null ? ModelTier.above(own, config.agent().tiersFor(runtime)) : at;
    stateService.reduce(
        taskId,
        (reducer, task) ->
            reducer.turns().sessionStartedOver(task).withWork(w -> w.withTier(tier)));
    String session = sessionIn(config, taskId);
    taskWindows.openTaskWindow(
        session,
        taskWindows.sessionName(config.viewer().session()),
        taskId,
        alias,
        worktreePath,
        mode,
        tier == null ? own : tier.current());
    return session;
  }

  /** The notes' `next-model:` wins over `agent.model`; blank is the CLI's own default. */
  private String modelFor(Path worktree, ConfigFile config) {
    List<String> models = config.agent().modelsFor(runtime);
    return FileIo.read(worktree.resolve(Artifact.NOTES.fileName()))
        .flatMap(TaskNotes::nextModel)
        .or(() -> Optional.of(config.agent().modelOrInherited()))
        .filter(models::contains)
        .orElse("");
  }

  private String sessionIn(ConfigFile config, String taskId) {
    String base = taskWindows.sessionName(config.viewer().session());
    return config.viewer().sharedView() ? base : base + "-" + TaskName.slug(taskId);
  }
}
