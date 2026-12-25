package dev.jagt.orchestrator.service.stop;

import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.LoopBreaker;
import dev.jagt.orchestrator.flow.StepPolicy;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.stop.StopDue;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.Standing;
import java.time.Clock;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * The usecase door to a task's stop: tripped by the loop breaker or a miss, announced once, cleared
 * by a lift or by the read its trigger names.
 */
@Service
@RequiredArgsConstructor
public class TaskStops {

  public static final int MAX_EVIDENCE = 4_000;
  private static final String CUT = "\n[cut]";

  private final StopPolicy policy;
  private final StateService stateService;
  private final Clock clock;
  private final FlowRules rules;

  /** The stop standing once this one was set: an earlier stop stands, and keeps its own words. */
  public Optional<TaskStop> stop(String taskId, TaskStop.Trigger trigger, String evidence) {
    String bounded =
        evidence.length() <= MAX_EVIDENCE ? evidence : evidence.substring(0, MAX_EVIDENCE) + CUT;
    return trip(taskId, task -> task, _ -> Optional.of(new StopDue(trigger, bounded)));
  }

  /** The stop of a row, set as {@link #stop(String, TaskStop.Trigger, String)} sets one. */
  public Optional<TaskStop> stop(String taskId, StopDue due) {
    return stop(taskId, due.trigger(), due.evidence());
  }

  /** A pause the human ordered in words, held to the same offer as their press. */
  public String pauseOnWord(String taskIdOrAlias, String reason) {
    String taskId = stateService.canonicalTaskId(taskIdOrAlias);
    TaskState task = stateService.task(taskId).orElseThrow(() -> Refusal.noSuchTask(taskIdOrAlias));
    if (!rules.allows(task.standing().status(), TaskAction.PAUSE, Facts.projected(task))) {
      throw new Refusal(
          Refusal.Code.NOT_AVAILABLE,
          "pause is not available for " + taskId + " (it is " + task.standing().status() + ")");
    }
    stop(taskId, TaskStop.Trigger.PAUSE, reason);
    return "pause " + taskId + ": nothing of jagt moves it until the human lifts the stop";
  }

  /**
   * False where a round of {@code step}, a move too, would run past a ceiling, which stops the
   * task, or a stop stands.
   */
  public boolean roundDue(String taskId, String step) {
    LoopBreaker breaker = policy.breakers().current();
    return trip(
            taskId,
            task -> task,
            task ->
                breaker
                    .beforeRound(
                        step, task.work().turnOrNone(), task.round().trailOrNone(), clock.millis())
                    .or(() ->
                        breaker.beforeMove(
                            task.standing().history(), task.round().trailOrNone(), clock.millis())))
        .isEmpty();
  }

  /**
   * False where one more unattended move would run past the hour's ceiling, which stops the task,
   * or a stop stands.
   */
  public boolean moveDue(String taskId) {
    LoopBreaker breaker = policy.breakers().current();
    return trip(
            taskId,
            task -> task,
            task ->
                breaker.beforeMove(
                    task.standing().history(), task.round().trailOrNone(), clock.millis()))
        .isEmpty();
  }

  public boolean mayShip(String taskId) {
    LoopBreaker breaker = policy.breakers().current();
    return trip(
            taskId,
            task -> task,
            task ->
                breaker.beforeShip(
                    task.round().trailOrNone(), task.standing().history(), clock.millis()))
        .isEmpty();
  }

  public boolean stopped(String taskId) {
    return stateService.task(taskId).filter(taskState -> taskState.work().stopped()).isPresent();
  }

  /** Whether a stop of {@code trigger} stands on the task. */
  public boolean standing(String taskId, TaskStop.Trigger trigger) {
    return stateService
        .task(taskId)
        .map(taskState -> taskState.work().stop())
        .filter(stop -> stop.trigger() == trigger)
        .isPresent();
  }

  /** The stop standing once {@code record} ran and {@code check} read what it recorded. */
  Optional<TaskStop> trip(
      String taskId,
      UnaryOperator<TaskState> record,
      Function<TaskState, Optional<StopDue>> check) {
    AtomicReference<@Nullable TaskStop> standing = new AtomicReference<>();
    AtomicReference<@Nullable TaskStop> tripped = new AtomicReference<>();
    AtomicReference<@Nullable TaskState> stoppedTask = new AtomicReference<>();
    stateService.reduce(
        taskId,
        (reducer, task) -> tripOn(reducer, task, record, check, standing, tripped, stoppedTask));
    Optional.ofNullable(tripped.get())
        .ifPresent(stop ->
            policy
                .announcements()
                .announce(taskId, Objects.requireNonNull(stoppedTask.get()), stop));
    return Optional.ofNullable(standing.get());
  }

  private TaskState tripOn(
      TaskReducer reducer,
      TaskState task,
      UnaryOperator<TaskState> record,
      Function<TaskState, Optional<StopDue>> check,
      AtomicReference<@Nullable TaskStop> standing,
      AtomicReference<@Nullable TaskStop> tripped,
      AtomicReference<@Nullable TaskState> stoppedTask) {
    if (task.work().stopped()) {
      standing.set(task.work().stop());
      return task.withStanding(Standing::withoutOwedStops);
    }
    TaskState recorded = record.apply(task);
    long now = clock.millis();
    Optional<TaskStop> stop = check.apply(recorded).map(due -> StepPolicy.stop(due, now));
    TaskState after = stop.map(s -> reducer.standing().stop(recorded, s, now)).orElse(recorded);
    stop.ifPresent(tripped::set);
    stop.ifPresent(_ -> stoppedTask.set(after));
    stop.ifPresent(standing::set);
    return after;
  }
}
