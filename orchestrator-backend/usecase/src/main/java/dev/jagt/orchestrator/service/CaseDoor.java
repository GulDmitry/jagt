package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.config.MasterCases;
import dev.jagt.orchestrator.config.role.CaseBook;
import dev.jagt.orchestrator.config.role.brief.SessionCases;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.log.MissLog;
import dev.jagt.orchestrator.service.stop.StopDoors;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.Step;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * A step goes to a session only where a case sends it at the task's status, whoever relays it, and
 * the Master presses a verb only where a Master case allows it and its human did not keep it; a
 * miss stops the task for the human.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CaseDoor {

  private final SessionCases cases;
  private final MasterCases masterCases;
  private final StateService stateService;
  private final MissLog misses;
  private final StopDoors doors;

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
    if (doors.lifts().arbiterKeeps(taskId, action)) {
      throw new Refusal(
          Refusal.Code.NOT_AVAILABLE, action.label() + " is kept for the human: mine names it.");
    }
    if (action == TaskAction.LIFT && doors.lifts().arbiterLiftsSpent(taskId)) {
      throw new Refusal(
          Refusal.Code.NOT_AVAILABLE,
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
    return CaseBook.StepInitiator.MASTER.equals(by());
  }

  private static CaseBook.StepInitiator by() {
    return CaseBook.StepInitiator.of(OriginContext.current(), OriginContext.checker());
  }

  private boolean refused(String id, Step step, TaskStatus status) {
    CaseBook.StepInitiator by = by();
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
    doors
        .stops()
        .stop(
            id,
            TaskStop.Trigger.MISS,
            "no case sends " + step.id() + " at " + status + ", set off by " + by.id());
    return false;
  }

  private boolean allows(String id, String move, TaskStatus status) {
    if (masterCases.book().sends(move, status, CaseBook.StepInitiator.MASTER)) {
      return true;
    }
    misses.record(id, move, status, CaseBook.StepInitiator.MASTER);
    log.atWarn()
        .setMessage("move refused")
        .addKeyValue("task", id)
        .addKeyValue("step", move)
        .addKeyValue("status", status)
        .addKeyValue("by", CaseBook.StepInitiator.MASTER.id())
        .addKeyValue("cause", "no arbiter case allows it at this status")
        .addKeyValue("effect", "the move not made, the task stopped")
        .addKeyValue("fix", MasterCases.FILE)
        .log();
    doors
        .stops()
        .stop(id, TaskStop.Trigger.MISS, "no arbiter case allows " + move + " at " + status);
    return false;
  }

  /**
   * A round of a loop no thread count measures goes only while it runs below its ceiling; past it
   * the task stops.
   */
  public boolean roundDue(String taskId, String step) {
    return doors.stops().roundDue(stateService.canonicalTaskId(taskId), step);
  }

  /**
   * The door's answer, with the status it read to give it: unknown for a task jagt does not hold.
   */
  public record Admission(boolean admitted, @Nullable TaskStatus status) {}
}
