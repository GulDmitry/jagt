package dev.jagt.orchestrator.job.conflict;

import dev.jagt.orchestrator.flow.StepPolicy;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.job.deploy.DeployConflicts;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.presence.DowntimeRecord;
import dev.jagt.orchestrator.service.turn.TaskTurns;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.turn.Turn;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.slf4j.spi.LoggingEventBuilder;
import org.springframework.stereotype.Component;

/**
 * A handed deploy conflict whose worktree and pipeline stop moving goes to the Master where it
 * answers, then to the human: each once, kept in the task's state.
 */
@Component
@RequiredArgsConstructor
@Slf4j
class ConflictStall {

  private final StateService stateService;
  private final ConfigService config;
  private final Clock clock;
  private final TaskTurns turns;
  private final DowntimeRecord downtimes;

  boolean handed(String taskId) {
    return stateService
        .task(taskId)
        .flatMap(task -> task.work().currentConflict(task.standing()))
        .filter(Conflict::handed)
        .isPresent();
  }

  void watch(String taskId, DeployConflicts.WaitingConflict conflict) {
    long now = clock.millis();
    Duration after = config.load().conflictStallOrDefault();
    AtomicReference<Conflict.@Nullable Told> told = new AtomicReference<>();
    stateService.reduce(
        taskId, (reducer, task) -> stalledOn(reducer, task, conflict, now, after, told));
    Optional.ofNullable(told.get()).ifPresent(stop -> announce(taskId, stop, after));
  }

  private TaskState stalledOn(
      TaskReducer reducer,
      TaskState task,
      DeployConflicts.WaitingConflict conflict,
      long now,
      Duration after,
      AtomicReference<Conflict.@Nullable Told> told) {
    TaskState seen =
        reducer
            .deploys()
            .deployStepped(task, new DeployStep.Seen(moved(conflict.progress(), task)), now);
    Optional<Conflict> due =
        seen.work()
            .currentConflict(seen.standing())
            .filter(standing ->
                standing.due(after.plusMillis(downtimes.overlap(standing.movedAt(), now)), now));
    if (due.isEmpty()) {
      return seen;
    }
    String reason = due.get().reason(conflict.worktree().toString());
    if (!due.get().askedTheArbiter() && arbiterAnswers(seen)) {
      return reducer
          .deploys()
          .conflictReferred(seen, "The " + kindOf(seen) + " conflict stalled: " + reason, now);
    }
    TaskState stalled = reducer.deploys().deployStepped(seen, new DeployStep.Told(reason), now);
    Optional<String> unowned =
        config.load().arbiter().answerHeldByNoOne("the conflict stalled: " + reason);
    if (unowned.isPresent()) {
      return reducer
          .books()
          .stopOwed(stalled, StepPolicy.stop(StepPolicy.StopRow.UNOWNED.due(unowned.get()), now));
    }
    stalled.work().currentConflict(stalled.standing()).map(Conflict::told).ifPresent(told::set);
    return stalled;
  }

  /** The worktree's progress with the deploy's pipeline state folded in, which a fix moves. */
  private static Conflict.Progress moved(Conflict.Progress worktree, TaskState task) {
    Deployment deployment = task.work().deploymentOrNone();
    return new Conflict.Progress(
        worktree.unmerged(),
        worktree.staged(),
        worktree.digest() + ":" + deployment.redPending() + ":" + deployment.heldByRedPipeline());
  }

  /**
   * The question a session would put here, were it the one asking, goes to the Master: the same
   * fact {@code MasterQuestionJob} answers by.
   */
  private boolean arbiterAnswers(TaskState task) {
    return !task.standing().report().asks()
        && turns.asking(task, config.load().arbiter().profile()) == Turn.Holder.Fixed.ARBITER;
  }

  private static String kindOf(TaskState task) {
    return Facts.revertConflicted(task) ? "revert" : "deploy";
  }

  private void announce(String taskId, Conflict.Told stop, Duration after) {
    Optional<TaskState> task = stateService.task(taskId);
    String alias = task.map(taskState -> taskState.ticket().alias()).orElse(taskId);
    String kind = task.map(ConflictStall::kindOf).orElse("deploy");
    LoggingEventBuilder event =
        "revert".equals(kind)
            ? log.atWarn().setMessage("revert conflict stalled")
            : log.atWarn().setMessage("deploy conflict stalled");
    event
        .addKeyValue("task", taskId)
        .addKeyValue("alias", alias)
        .addKeyValue(
            "cause", "no change in the " + kind + " worktree for " + after.toMinutes() + " min")
        .addKeyValue("said", stop.reason())
        .addKeyValue("effect", "the human is told once; the " + kind + " waits")
        .addKeyValue(
            "fix", "resolve it in the " + kind + " worktree, git add, then " + kind + " " + alias)
        .log();
  }
}
