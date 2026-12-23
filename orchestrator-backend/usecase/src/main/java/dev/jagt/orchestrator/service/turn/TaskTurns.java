package dev.jagt.orchestrator.service.turn;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.ConfiguredReach;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.Turns;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.flow.session.StopHold;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import java.time.Clock;
import java.util.Optional;
import java.util.function.UnaryOperator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * A task's turn, written into the task so a restart keeps it; whoever it passes to is {@link
 * Turns#next}'s answer.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TaskTurns {

  private final StateService stateService;
  private final Clock clock;
  private final Checkers checkers;
  private final ConfiguredReach reach;

  public Turn.Holder next(TaskState task, Arbiter.Profile profile) {
    return holder(task, task.standing().report(), profile);
  }

  /** No open request of the task names a deploy branch: the one fact that refuses a deploy. */
  public boolean undeployable(TaskState task) {
    return reach.of(task).undeployable();
  }

  /** Whose turn it would be were the session to put a question here. */
  public Turn.Holder asking(TaskState task, Arbiter.Profile profile) {
    return holder(task, AgentReport.QUESTION, profile);
  }

  private Turn.Holder holder(TaskState task, AgentReport report, Arbiter.Profile profile) {
    return Turns.next(
        task.standing().status(),
        report,
        task.work().stopped() ? StopHold.HUMAN : StopHold.NONE,
        checkers.of(task),
        profile,
        Facts.projected(task).withReach(reach.of(task)));
  }

  public Turn of(String taskId) {
    return stateService
        .task(stateService.canonicalTaskId(taskId))
        .map(taskState -> taskState.work().turnOrNone())
        .orElse(Turn.none());
  }

  public Optional<SessionStanding> standing(String taskId) {
    return stateService.task(stateService.canonicalTaskId(taskId)).map(SessionStanding::of);
  }

  public void opened(String taskId, String step, String digest, @Nullable TaskStatus checked) {
    stateService.updateTask(stateService.canonicalTaskId(taskId), opening(step, digest));
    if (checked != null) {
      stateService.updateTask(
          stateService.canonicalTaskId(taskId),
          task -> task.withWork(w -> w.withMark(Turn.sentKey(step), checked.name())));
    }
    announced(taskId, step, checked);
  }

  /**
   * Puts {@code before} back where the turn is still the {@code opened} one; a turn moved on since
   * stays.
   */
  public boolean restored(String taskId, Turn opened, Turn before) {
    boolean[] restored = new boolean[1];
    stateService.reduce(
        stateService.canonicalTaskId(taskId),
        (reducer, task) -> {
          restored[0] = task.work().turnOrNone().sameTurnAs(opened);
          return restored[0] ? reducer.turns().turnRestored(task, before) : task;
        });
    return restored[0];
  }

  /** The write that opens the session's turn, for a caller that makes it part of a larger one. */
  public UnaryOperator<TaskState> opening(String step, String digest) {
    return task ->
        stateService
            .reducer()
            .turns()
            .relayed(task, step, digest, answeredBy(task), clock.millis());
  }

  private static String answeredBy(TaskState task) {
    return Turn.digestOf(
        task.standing().history().reversed().stream()
            .filter(move -> move.origin() == ActionOrigin.MCP)
            .findFirst()
            .map(move -> move.status() + "\n" + (move.why() == null ? "" : move.why()))
            .orElse(""));
  }

  /**
   * {@code checked} is the status the door admitted the step at, not the one the task holds by now.
   */
  public void announced(String taskId, String step, @Nullable TaskStatus checked) {
    String id = stateService.canonicalTaskId(taskId);
    log.atInfo()
        .setMessage("turn opened")
        .addKeyValue("task", id)
        .addKeyValue("step", step)
        .addKeyValue("status", checked == null ? "unknown" : checked)
        .addKeyValue("turn", of(id).id())
        .log();
  }

  /**
   * The {@code role}'s read of {@code step} ended: its turn closes where it still stands, and a
   * turn opened since stays.
   */
  public void closed(String taskId, String role, String step, String digest) {
    stateService.reduce(
        stateService.canonicalTaskId(taskId),
        (reducer, task) ->
            reducer
                .deploys()
                .checkerReadEnded(task, role, step, digest, task.standing().lastActiveAt()));
  }

  /** The turn the task's last report answered, passed to whoever holds it now. */
  public static TaskState closed(TaskReducer reducer, TaskState task) {
    return reducer.turns().turnClosed(task, task.standing().lastActiveAt());
  }
}
