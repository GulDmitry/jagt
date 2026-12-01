package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.config.MasterCases;
import dev.jagt.orchestrator.config.role.CaseBook;
import dev.jagt.orchestrator.config.role.SessionCases;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.log.MissLog;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * A step goes to a session only where a case sends it at the task's status, whoever relays it; the
 * session's reply closes its turn only where a case of that step takes it, and the Master presses a
 * verb only where a Master case allows it and its human did not keep it; a miss stops the task for
 * the human.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CaseDoor {

  private final SessionCases cases;
  private final MasterCases masterCases;
  private final StateService stateService;
  private final MissLog misses;
  private final TaskStops stops;

  /**
   * The door's answer, with the status it read to give it: unknown for a task jagt does not hold.
   */
  public record Admission(boolean admitted, @Nullable TaskStatus status) {}

  /** A task jagt does not hold is left to the relay, which refuses it by name. */
  public Admission opens(String taskId, Step step) {
    String id = stateService.canonicalTaskId(taskId);
    Optional<TaskStatus> status =
        stateService.task(id).map(taskState -> taskState.standing().status());
    if (status.isEmpty()) {
      return new Admission(true, null);
    }
    boolean admitted =
        cases.book().sends(step.id(), status.get(), by()) || refused(id, step, status.get());
    return new Admission(admitted, status.get());
  }

  /**
   * Only the Master's press is held to a case; a verb its human keeps in {@code mine} is refused it
   * outright, and a lift past the Master's bound too.
   */
  public boolean presses(String taskId, TaskAction action) {
    if (!byTheArbiter()) {
      return true;
    }
    if (stops.arbiterKeeps(taskId, action)) {
      throw new Refusal(
          Refusal.Code.ACTION_NOT_AVAILABLE,
          action.label() + " is kept for the human: mine names it.");
    }
    if (action == TaskAction.LIFT && stops.arbiterLiftsSpent(taskId)) {
      throw new Refusal(
          Refusal.Code.ACTION_NOT_AVAILABLE,
          action.label() + " is the human's: the arbiter's lift since their last is spent.");
    }
    return held(taskId, action.id());
  }

  /** Only the Master's move is held to a case: any other passes. */
  public boolean presses(String taskId, String move) {
    return !byTheArbiter() || held(taskId, move);
  }

  private boolean held(String taskId, String move) {
    String id = stateService.canonicalTaskId(taskId);
    Optional<TaskStatus> status =
        stateService.task(id).map(taskState -> taskState.standing().status());
    return status.isEmpty() || allows(id, move, status.get());
  }

  /** Whether what runs now runs as the Master: the one answer to who that is. */
  public static boolean byTheArbiter() {
    return CaseBook.By.MASTER.equals(by());
  }

  private static CaseBook.By by() {
    return CaseBook.By.of(OriginContext.current(), OriginContext.checker());
  }

  private boolean refused(String id, Step step, TaskStatus status) {
    CaseBook.By by = by();
    misses.record(id, step.id(), status, by);
    log.atWarn()
        .setMessage("step refused")
        .addKeyValue("task", id)
        .addKeyValue("step", step.id())
        .addKeyValue("status", status)
        .addKeyValue("by", by.id())
        .addKeyValue("cause", "no case sends it at this status")
        .addKeyValue("effect", "nothing relayed, the task stopped")
        .addKeyValue("fix", SessionCases.FILE)
        .log();
    stops.stop(
        id,
        TaskStop.Trigger.MISS,
        "no case sends " + step.id() + " at " + status + ", set off by " + by.id());
    return false;
  }

  private boolean allows(String id, String move, TaskStatus status) {
    if (masterCases.book().sends(move, status, CaseBook.By.MASTER)) {
      return true;
    }
    misses.record(id, move, status, CaseBook.By.MASTER);
    log.atWarn()
        .setMessage("move refused")
        .addKeyValue("task", id)
        .addKeyValue("step", move)
        .addKeyValue("status", status)
        .addKeyValue("by", CaseBook.By.MASTER.id())
        .addKeyValue("cause", "no arbiter case allows it at this status")
        .addKeyValue("effect", "the move not made, the task stopped")
        .addKeyValue("fix", MasterCases.FILE)
        .log();
    stops.stop(id, TaskStop.Trigger.MISS, "no arbiter case allows " + move + " at " + status);
    return false;
  }

  /**
   * A step whose telling failed after it was claimed: the claim is undone and the task waits for
   * the human.
   */
  public void undelivered(String taskId, String step, String cause) {
    stops.stop(
        stateService.canonicalTaskId(taskId),
        TaskStop.Trigger.UNDELIVERED,
        step + " could not be told to the session: " + cause);
  }

  /**
   * A round of a loop no thread count measures goes only while it runs below its ceiling; past it
   * the task stops.
   */
  public boolean roundDue(String taskId, String step) {
    return stops.roundDue(stateService.canonicalTaskId(taskId), step);
  }

  /**
   * A plain reply restating the status the open step moved the task to, which no case of the step
   * takes: a progress note, which neither closes the turn nor stops the task.
   */
  public boolean notes(String taskId, TaskStatus reported, AgentReport kind) {
    String id = stateService.canonicalTaskId(taskId);
    Optional<TaskState> task = stateService.task(id);
    Turn turn = task.map(taskState -> taskState.work().turnOrNone()).orElse(Turn.none());
    boolean restates =
        kind == AgentReport.PLAIN
            && task.map(taskState -> taskState.standing().status() == reported).orElse(false);
    String sentAt = turn.sentAt();
    return restates
        && turn.open()
        && sentAt != null
        && !sentAt.equals(reported.name())
        && cases.book().replies(turn.step()).map(r -> !r.takes(reported, kind)).orElse(false);
  }

  /**
   * A reply with no turn open, or to a step no case names, is taken; a refused one stops the task.
   */
  public boolean takes(String taskId, TaskStatus reported, AgentReport kind) {
    String id = stateService.canonicalTaskId(taskId);
    Optional<TaskState> task = stateService.task(id);
    Turn turn = task.map(taskState -> taskState.work().turnOrNone()).orElse(Turn.none());
    Optional<CaseBook.Replies> expected =
        turn.open() ? cases.book().replies(turn.step()) : Optional.empty();
    if (expected.isEmpty() || expected.get().takes(reported, kind)) {
      return true;
    }
    String got = reported + "; " + CaseBook.Replies.kind(kind);
    misses.refused(
        id, turn.step(), task.orElseThrow().standing().status(), got, expected.get().toString());
    log.atWarn()
        .setMessage("reply refused")
        .addKeyValue("task", id)
        .addKeyValue("step", turn.step())
        .addKeyValue("got", got)
        .addKeyValue("expected", expected.get().toString())
        .addKeyValue("cause", "no case of the step takes it")
        .addKeyValue("effect", "the report not applied, the task stopped")
        .addKeyValue("fix", SessionCases.FILE)
        .log();
    stops.stop(
        id,
        TaskStop.Trigger.MISS,
        "no case of " + turn.step() + " takes " + got + ", only " + expected.get());
    return false;
  }
}
