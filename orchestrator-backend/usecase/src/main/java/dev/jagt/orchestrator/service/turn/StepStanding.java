package dev.jagt.orchestrator.service.turn;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.task.turn.Turn;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Whether a task still stands where a step's caller read it, and the logs of a step that does not.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class StepStanding {

  private final TaskTurns turns;

  /** Where the task stands now, for a caller with no read of its own to decide on. */
  public SessionStanding standing(String taskId) {
    return turns.standing(taskId).orElse(SessionStanding.ABSENT);
  }

  /**
   * Throws where the task moved on since the claim's read, before any door records a miss against
   * it.
   */
  public void requireStanding(String taskId, Step step, StepRelay.Claim claim) {
    SessionStanding now = standing(taskId);
    if (!now.equals(claim.read()) && !now.equals(SessionStanding.ABSENT)) {
      throw dropped(taskId, step.id(), claim);
    }
  }

  /**
   * Throws where the task no longer stands where the caller read it, before any door records a miss
   * against it.
   */
  public void requireStanding(String taskId, String step, SessionStanding read) {
    SessionStanding now = standing(taskId);
    if (!now.equals(read)) {
      throw dropped(taskId, step, read.turn(), now.turn());
    }
  }

  public TaskMovedOn dropped(String taskId, String step, StepRelay.Claim claim) {
    return dropped(taskId, step, claim.read().turn(), turns.of(taskId).id());
  }

  private TaskMovedOn dropped(String taskId, String step, long turn, long turnNow) {
    log.atInfo()
        .setMessage("step dropped")
        .addKeyValue("task", taskId)
        .addKeyValue("step", step)
        .addKeyValue("turn", turn)
        .addKeyValue("turnNow", turnNow)
        .addKeyValue("cause", "the task moved on while the step was decided")
        .addKeyValue("effect", "nothing relayed, the status left as it is")
        .log();
    return new TaskMovedOn(taskId);
  }

  public void undone(
      String taskId, String step, StepRelay.Claim claim, Turn opened, RuntimeException failure) {
    String effect =
        claim.undo().test(opened) ? "the claim undone" : "the task had moved on, left as it is";
    if (failure instanceof Processes.Stopped) {
      log.atInfo()
          .setMessage("claimed step stopped with jagt")
          .addKeyValue("task", taskId)
          .addKeyValue("step", step)
          .addKeyValue("effect", effect)
          .log();
    } else {
      log.atError()
          .setMessage("claimed step failed")
          .addKeyValue("task", taskId)
          .addKeyValue("step", step)
          .addKeyValue("cause", failure.toString())
          .addKeyValue("effect", effect)
          .setCause(failure)
          .log();
    }
  }
}
