package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.service.worktree.FileIo;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.plan.Artifact;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.orchestrator.task.usage.ModelTier;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Starting a session over with the old conversation carried, waiting while a human holds the
 * window.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FreshStarts {

  private final AgentWindows windows;
  private final HumanInWindow human;
  private final StateService stateService;
  private final CarriedBlock carried;
  private final FreshStartBudget budget;

  private static final String HUMAN_IN_WINDOW =
      "the human has unsent input or an open exchange in the agent's window";

  private static final String RESTARTED = "the server restarted while the start waited for memory";

  private final ConcurrentMap<String, FreshWait> freshWaits = new ConcurrentHashMap<>();
  private final Set<String> readAfterStart = ConcurrentHashMap.newKeySet();

  /** What a request to start a fresh session came to. */
  enum Start {
    STARTED,
    WAITING,
    WITHHELD
  }

  Start startWhenFree(String taskId, TaskState task, String cause) {
    if (human.holds(windows.session(taskId), taskId)) {
      waits(taskId, task.ticket().alias(), cause, null, HUMAN_IN_WINDOW);
      return Start.WAITING;
    }
    if (startFresh(taskId, task, cause, null)) {
      return Start.STARTED;
    }
    return freshWaits.containsKey(taskId) ? Start.WAITING : Start.WITHHELD;
  }

  /** An unanswered question of the agent: a fresh window would close it. */
  boolean questionOpen(String taskId) {
    return human.questionOpen(taskId);
  }

  /**
   * The instructions are on disk already; what ends the wait is the human leaving, the window dying
   * or the task going.
   */
  private void waits(
      String taskId, @Nullable String alias, String cause, @Nullable ModelTier at, String why) {
    if (freshWaits.putIfAbsent(taskId, new FreshWait(alias, cause, false, at)) != null) {
      return;
    }
    log.atInfo()
        .setMessage("fresh start waits")
        .addKeyValue("task", taskId)
        .addKeyValue("alias", alias)
        .addKeyValue("cause", why)
        .addKeyValue("start", cause)
        .log();
  }

  /**
   * One read of a standing wait: the human must be seen gone twice running before the fresh session
   * starts.
   */
  public void startWaitingWhenFree(String taskId) {
    FreshWait wait = freshWaits.get(taskId);
    if (wait == null) {
      startAgainAfterRestart(taskId);
      return;
    }
    Optional<TaskState> task = stateService.task(taskId);
    if (task.isEmpty()) {
      freshWaits.remove(taskId, wait);
      log.atInfo()
          .setMessage("fresh start dropped")
          .addKeyValue("task", taskId)
          .addKeyValue("alias", wait.alias())
          .addKeyValue("cause", "the task is gone")
          .log();
      return;
    }
    Optional<Boolean> holds = humanHoldsRead(windows.session(taskId), taskId);
    if (holds.isEmpty()) {
      return;
    }
    if (holds.get() || !wait.free()) {
      freshWaits.replace(taskId, wait, wait.seen(!holds.get()));
    } else if (budget.shortage(taskId).isEmpty() && freshWaits.remove(taskId, wait)) {
      log.atInfo()
          .setMessage("fresh start proceeds")
          .addKeyValue("task", taskId)
          .addKeyValue("alias", wait.alias())
          .addKeyValue("cause", "the human left the agent's window")
          .log();
      startFresh(taskId, task.get(), wait.cause(), wait.at());
    }
  }

  /**
   * A wait ends with the process but its mark stays stored: the first read of a task in this
   * process starts the session that mark held back, a raised tier lost.
   */
  private void startAgainAfterRestart(String taskId) {
    if (!readAfterStart.add(taskId)) {
      return;
    }
    stateService
        .task(taskId)
        .filter(task -> task.work().turnOrNone().mark(Turn.START_WAITS) != null)
        .ifPresent(task -> {
          log.atInfo()
              .setMessage("fresh start proceeds")
              .addKeyValue("task", taskId)
              .addKeyValue("alias", task.ticket().alias())
              .addKeyValue("cause", "the server restarted while the start waited")
              .log();
          startFresh(taskId, task, RESTARTED, null);
        });
  }

  private Optional<Boolean> humanHoldsRead(String session, String taskId) {
    try {
      return Optional.of(human.holds(session, taskId));
    } catch (IllegalStateException unread) {
      log.atDebug()
          .setMessage("fresh start wait unread")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", unread.toString())
          .log();
      return Optional.empty();
    }
  }

  /**
   * False where the budget withholds the start, the instructions staying written, or where the
   * memory has no room for one more session: the start then waits for it.
   */
  boolean startFresh(String taskId, TaskState task, String cause, @Nullable ModelTier at) {
    Optional<String> shortage = budget.shortage(taskId);
    if (shortage.isPresent()) {
      waits(taskId, task.ticket().alias(), cause, at, shortage.get());
      return false;
    }
    if (budget.admit(taskId, cause) != FreshStartBudget.Verdict.OPEN) {
      return false;
    }
    log.atInfo()
        .setMessage("agent session started fresh")
        .addKeyValue("task", taskId)
        .addKeyValue("alias", task.ticket().alias())
        .addKeyValue("cause", cause)
        .log();
    Path contextFile =
        Path.of(task.placement().worktreePath()).resolve(Artifact.CONTEXT.fileName());
    synchronized (windows.contextLock(taskId)) {
      FileIo.read(contextFile)
          .ifPresent(held -> FileIo.write(contextFile, carried.after(held, task)));
    }
    windows.openTab(
        taskId,
        taskId,
        task.ticket().alias(),
        Path.of(task.placement().worktreePath()),
        LaunchMode.WORK,
        at);
    return true;
  }

  private record FreshWait(
      @Nullable String alias, String cause, boolean free, @Nullable ModelTier at) {
    FreshWait seen(boolean nowFree) {
      return new FreshWait(alias, cause, nowFree, at);
    }
  }
}
