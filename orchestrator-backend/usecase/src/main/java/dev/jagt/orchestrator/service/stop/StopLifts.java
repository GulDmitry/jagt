package dev.jagt.orchestrator.service.stop;

import dev.jagt.orchestrator.flow.StandingMoves;
import dev.jagt.orchestrator.flow.StepPolicy;
import dev.jagt.orchestrator.flow.VerificationBeat;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.session.StopHold;
import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.stop.StopDue;
import dev.jagt.orchestrator.task.stop.StopTriage;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import java.time.Clock;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** A stop's lift, by the human, a deploy or the Master, and what the Master may lift. */
@Service
@RequiredArgsConstructor
public class StopLifts {

  private final StopPolicy policy;
  private final StateService stateService;
  private final Clock clock;

  /**
   * The stop keyed {@code key}, a loop the Master did not lift, re-typed {@code due} in place and
   * announced; empty where another stands or none.
   */
  public Optional<TaskStop> retyped(String taskId, String key, StopDue due) {
    AtomicReference<@Nullable TaskState> retyped = new AtomicReference<>();
    long now = clock.millis();
    TaskStop stop = StepPolicy.stop(due, now);
    stateService.reduce(
        taskId,
        (reducer, task) -> {
          TaskState after = reducer.standing().retyped(task, key, stop, now);
          TaskStop standing = after.work().stop();
          retyped.set(standing != null && standing.key().equals(stop.key()) ? after : null);
          return after;
        });
    TaskState after = retyped.get();
    if (after == null) {
      return Optional.empty();
    }
    TaskStop standing = Objects.requireNonNull(after.work().stop());
    policy.announcements().announce(taskId, after, standing);
    return Optional.of(standing);
  }

  /** Writes the read onto the standing stop only while that stop is the one it was made for. */
  public void triaged(String taskId, String stopKey, StopTriage read) {
    stateService.reduce(taskId, (reducer, task) -> reducer.standing().triaged(task, stopKey, read));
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
            reducer
                .standIn()
                .arbiterLiftedStops(
                    reducer.standing().lift(task, clock.millis()),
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
        (reducer, task) -> {
          StandingMoves standing = reducer.standing();
          long now = clock.millis();
          TaskState lifted = nextTier ? standing.escalated(task, now) : standing.lift(task, now);
          int lifts = byTheArbiter ? task.work().arbiterOrNone().liftedStops() + 1 : 0;
          TaskState untold = reducer.gates().untold(lifted, ToldOnce.Kind.VERIFY_FAILED);
          return reducer.standIn().arbiterLiftedStops(VerificationBeat.cleared(untold), lifts);
        });
    return nextTier;
  }

  /** A deploy by a human restores the Master's lifts, whether or not a stop stands. */
  public void restoreArbiterLifts(String taskId) {
    stateService.reduce(taskId, (reducer, task) -> reducer.standIn().arbiterLiftedStops(task, 0));
  }
}
