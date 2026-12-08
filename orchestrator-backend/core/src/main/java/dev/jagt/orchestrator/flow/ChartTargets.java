package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.task.TaskStatus.APPROVED;
import static dev.jagt.orchestrator.task.TaskStatus.CI_FAILED;
import static dev.jagt.orchestrator.task.TaskStatus.PLAN_PENDING;
import static dev.jagt.orchestrator.task.TaskStatus.REVIEWED;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.deploy.RedCause;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * What the chart's landings add up to: the statuses an action leads to, a report redirects from or
 * a plan may come first at.
 */
final class ChartTargets {

  private final TaskChart chart;
  private volatile @Nullable Set<TaskStatus> ranTargets;

  ChartTargets(TaskChart chart) {
    this.chart = chart;
  }

  /** Every status some action's outcome leads to; a task that is gone is written nothing. */
  Set<TaskStatus> ranTargets() {
    Set<TaskStatus> kept = ranTargets;
    if (kept == null) {
      kept = Collections.unmodifiableSet(compute());
      ranTargets = kept;
    }
    return kept;
  }

  private Set<TaskStatus> compute() {
    Set<TaskStatus> targets = EnumSet.noneOf(TaskStatus.class);
    List<TaskMove> moves = ranMoves();
    for (TaskStatus from : TaskStatus.values()) {
      for (TaskMove move : moves) {
        chart.land(from, move).ifPresent(targets::add);
      }
    }
    return targets;
  }

  private static List<TaskMove> ranMoves() {
    return Arrays.stream(TaskAction.values())
        .flatMap(action ->
            Arrays.stream(Outcome.Kind.values())
                .filter(outcome -> outcome != Outcome.Kind.GONE)
                .<TaskMove>map(outcome -> new TaskMove.Ran(action, outcome)))
        .toList();
  }

  /**
   * Statuses a verified hand-back is redirected from: the only way into them is a report that owes
   * verification.
   */
  Set<TaskStatus> verifiable() {
    Set<TaskStatus> from = EnumSet.noneOf(TaskStatus.class);
    TaskMove verified = new TaskMove.Verified(true);
    for (TaskStatus status : TaskStatus.values()) {
      if (chart.land(status, verified).isPresent()) {
        from.add(status);
      }
    }
    return from;
  }

  /**
   * Whether a plan can still come first for a task in {@code status}: it has written nothing from
   * the code yet.
   */
  boolean planMayComeFirst(TaskStatus status) {
    return chart.land(status, new TaskMove.Reported(PLAN_PENDING, false)).isPresent();
  }

  /**
   * What a read of the review round concludes: a red run stops it unless it died on infrastructure
   * with a retry left.
   */
  static Optional<TaskStatus> readConcludes(
      boolean unresolved, boolean approved, Pipeline checks, RedCause cause, boolean retryLeft) {
    if (checks == Pipeline.RED) {
      return cause == RedCause.INFRASTRUCTURE && retryLeft
          ? Optional.empty()
          : Optional.of(CI_FAILED);
    }
    if (unresolved) {
      return Optional.empty();
    }
    if (approved) {
      return Optional.of(APPROVED);
    }
    return checks == Pipeline.GREEN ? Optional.of(REVIEWED) : Optional.empty();
  }
}
