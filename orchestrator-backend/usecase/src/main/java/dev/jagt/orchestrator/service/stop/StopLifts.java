package dev.jagt.orchestrator.service.stop;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.session.StopHold;
import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.stop.StopTriage;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** A stop's lift, by the human, a deploy or the Master, and what the Master may lift. */
@Service
@RequiredArgsConstructor
public class StopLifts {

  private final StopPolicy policy;
  private final StateService stateService;
  private final Clock clock;

  /** Writes the read onto the standing stop only while that stop is the one it was made for. */
  public void triaged(String taskId, String stopKey, StopTriage read) {
    stateService.reduce(taskId, (reducer, task) -> reducer.triaged(task, stopKey, read));
  }

  /** Whether the human keeps this verb from the Master, whatever phase the task stands in. */
  public boolean arbiterKeeps(String taskId, TaskAction action) {
    return stateService
        .task(stateService.canonicalTaskId(taskId))
        .filter(task -> policy.profiles().at(task).keeps(action, task))
        .isPresent();
  }

  /** Whether the Master spent the lifts it holds between two of the human's. */
  public boolean arbiterLiftsSpent(String taskId) {
    return stateService
        .task(stateService.canonicalTaskId(taskId))
        .filter(task -> task.work().arbiterOrNone().liftedStops() >= StopHold.LIFTS_PER_HUMAN)
        .isPresent();
  }

  /**
   * A human's lift, or a deploy's, restores the Master's lifts; the Master's own lift spends one.
   */
  public void lift(String taskId) {
    boolean byTheArbiter = CaseDoor.byTheArbiter();
    stateService.reduce(
        taskId,
        (reducer, task) ->
            reducer.arbiterLiftedStops(
                reducer.lift(task, clock.millis()),
                byTheArbiter ? task.work().arbiterOrNone().liftedStops() + 1 : 0));
  }

  /**
   * The {@code lift} verb: a repeated failure's lift leaves the session due on the next model tier;
   * true then.
   */
  public boolean liftPressed(String taskId) {
    boolean byTheArbiter = CaseDoor.byTheArbiter();
    boolean nextTier = stateService.task(taskId).filter(Facts::liftsOnNextTier).isPresent();
    stateService.reduce(
        taskId,
        (reducer, task) ->
            reducer.arbiterLiftedStops(
                reducer.untold(
                    nextTier
                        ? reducer.escalated(task, clock.millis())
                        : reducer.lift(task, clock.millis()),
                    ToldOnce.Kind.VERIFY_FAILED),
                byTheArbiter ? task.work().arbiterOrNone().liftedStops() + 1 : 0));
    return nextTier;
  }

  /** A deploy by a human restores the Master's lifts, whether or not a stop stands. */
  public void restoreArbiterLifts(String taskId) {
    stateService.reduce(taskId, (reducer, task) -> reducer.arbiterLiftedStops(task, 0));
  }
}
