package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** What a task's status allows and where an outcome leads it, answered by the task chart. */
public final class FlowRules {

  private final TaskChart chart;
  private final ChartTargets targets;

  public FlowRules(TaskChart chart) {
    this.chart = chart;
    targets = new ChartTargets(chart);
  }

  public boolean allows(TaskStatus status, TaskAction action, Facts facts) {
    return chart.offers(status, action, facts, ChartFacts.PROJECTED);
  }

  /** As above, for a press by {@code origin} on facts that read git and the stops. */
  public boolean allows(
      TaskStatus status, TaskAction action, Facts facts, @Nullable ActionOrigin origin) {
    return chart.offers(status, action, facts, origin);
  }

  /**
   * Why a press the chart does not offer is declined by what the press itself reads; empty where
   * none of those says no.
   */
  public Optional<Decline> declined(
      TaskStatus status, TaskAction action, Facts facts, @Nullable ActionOrigin origin) {
    return TaskOffers.declined(status, action, new ChartFacts(false, Map.of(), facts, origin));
  }

  /**
   * Every action legal for a task, what moves it on before what only looks at it — so no surface
   * sorts.
   */
  public List<TaskAction> allowed(TaskStatus status, Facts facts) {
    return Arrays.stream(TaskAction.values())
        .filter(action -> allows(status, action, facts))
        .sorted(Comparator.comparing(TaskAction::group))
        .toList();
  }

  /**
   * The status this outcome leads a task in {@code from} to, or empty to leave the task where it
   * is.
   */
  public Optional<TaskStatus> next(TaskStatus from, TaskAction action, Outcome.Kind outcome) {
    return outcome == Outcome.Kind.GONE
        ? Optional.empty()
        : chart.land(from, new TaskMove.Ran(action, outcome));
  }

  /** Whether the status a task got to while {@code action} ran stands against its outcome. */
  boolean outlives(TaskState moved, TaskAction action, Outcome.Kind outcome) {
    TaskStatus now = moved.standing().status();
    // A held status takes no report, so one that came in there set nothing.
    boolean reported =
        !StatusSets.holdsItsLine(now)
            && moved.work().session().reportedAt() >= moved.standing().statusSince();
    return reported || outcome == Outcome.Kind.RELAYED || next(now, action, outcome).isEmpty();
  }

  /**
   * Whether the table says anything at all about this action — a verb it does not mention can never
   * run.
   */
  public static boolean mentions(TaskAction action) {
    return TaskOffers.mentions(action);
  }

  /** Every status any action can lead to. */
  public Set<TaskStatus> targets() {
    return targets.ranTargets();
  }

  /**
   * Whether a plan can still come first for a task in {@code status}: it has written nothing from
   * the code yet.
   */
  public boolean planMayComeFirst(TaskStatus status) {
    return targets.planMayComeFirst(status);
  }

  /**
   * Statuses no action leads to and no task reports: a redirect in {@link ReportRules#reported} is
   * the only way in.
   */
  public Set<TaskStatus> redirects() {
    return targets.verifiable();
  }
}
