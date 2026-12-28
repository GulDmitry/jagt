package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.role.MasterPhase;
import dev.jagt.orchestrator.task.stop.StopDue;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.time.Duration;
import java.util.Optional;

/**
 * One step's row: how long a beat may stay silent, the retries, then the restarts a missed beat
 * earns before its named stop, and the reads a red result is given before it lands. A step with no
 * stop waits on a missed beat; its ending is a stop, or a move handing the task on. A stop of any
 * trigger is built here and nowhere else; the stops no step in flight ends on are {@link StopRow}s.
 */
public record StepPolicy(
    ProgressStep step, Duration deadline, int retries, int restarts, int redReads) {

  /**
   * The stops no beat of a step ends on: a loop guard, a usage limit, a stop a rule owes the task.
   * A row is named as its trigger, and no class but this one names that trigger to build a stop.
   */
  public enum StopRow {
    STALLED,
    SHIPS,
    ROUNDS,
    PACE,
    USAGE_LIMIT,
    MISS,
    ACCEPTANCE_UNREAD,
    ACCEPTANCE_FAILED,
    BUDGET,
    FRESH_STARTS,
    WAIT,
    NOT_REPRODUCIBLE,
    PROTECTED_PATH,
    UNOWNED;

    public TaskStop.Trigger trigger() {
      return TaskStop.Trigger.valueOf(name());
    }

    public StopDue due(String evidence) {
      return new StopDue(trigger(), evidence);
    }
  }

  public static TaskStop stop(TaskStop.Trigger trigger, long at, String evidence) {
    return new TaskStop(trigger, at, evidence);
  }

  public static TaskStop stop(StopDue due, long at) {
    return stop(due.trigger(), at, due.evidence());
  }

  static StepPolicy of(ProgressStep step, Budgets budgets) {
    Duration deadline = budgets.deadline(step);
    return switch (step) {
      case null -> throw new IllegalArgumentException("step");
      case ProgressStep.SessionTurn turn -> new StepPolicy(turn, deadline, 1, 1, 1);
      case ProgressStep.Verifying verification -> new StepPolicy(verification, deadline, 1, 0, 1);
      case ProgressStep.HostRead read -> new StepPolicy(read, deadline, 0, 0, 1);
      case ProgressStep.InfraRerun rerun ->
          new StepPolicy(rerun, deadline, ProgressStep.InfraRerun.RERUNS, 0, 2);
      case ProgressStep.JudgeRound round -> new StepPolicy(round, deadline, 1, 0, 0);
      case ProgressStep.Deploy deploy -> new StepPolicy(deploy, deadline, 1, 0, 1);
    };
  }

  Optional<Decision> ending(long now) {
    return switch (step) {
      case null -> throw new IllegalArgumentException("step");
      case ProgressStep.SessionTurn turn -> stopped(TaskStop.Trigger.SILENT, now);
      case ProgressStep.Verifying verification ->
          Optional.of(new Decision.Land(step, new TaskMove.Verified(true)));
      case ProgressStep.HostRead read -> stopped(TaskStop.Trigger.CHECKS, now);
      case ProgressStep.InfraRerun rerun -> stopped(TaskStop.Trigger.INFRA, now);
      case ProgressStep.JudgeRound round ->
          Optional.of(
              new Decision.Land(
                  step,
                  new TaskMove.MasterNoted(new MasterNote.Left("judge round"), MasterPhase.LEFT)));
      case ProgressStep.Deploy deploy -> stopped(TaskStop.Trigger.DEPLOY_UNREAD, now);
    };
  }

  private Optional<Decision> stopped(TaskStop.Trigger trigger, long now) {
    return Optional.of(new Decision.Stop(step, stop(trigger, now, trigger.reason())));
  }
}
