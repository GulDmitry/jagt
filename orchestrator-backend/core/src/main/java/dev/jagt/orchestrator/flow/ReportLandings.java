package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.deploy.RedCause;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.Optional;

/** Where a report, a tick or a read of the review round leaves a task, with no chart state read. */
public final class ReportLandings {

  private ReportLandings() {}

  /** Whether a task may be moved to {@code status} by its own agent rather than by jagt. */
  public static boolean reportable(TaskStatus status) {
    return StatusSets.REPORTED.contains(status);
  }

  /** Why a report may not end a ship turn of a task whose request is open, or empty when it may. */
  public static Optional<String> refusedAtShip(
      Turn turn, boolean requestOpen, TaskStatus to, AgentReport means) {
    if (notShipTurn(turn) || !requestOpen || to == TaskStatus.CI_POLLING || means.asks()) {
      return Optional.empty();
    }
    return Optional.of(
        to
            + " cannot end a ship while its request is open — report CI_POLLING with the request"
            + " link, or ask");
  }

  private static boolean notShipTurn(Turn turn) {
    return !turn.open() || !turn.step().equals(Step.SHIP.id());
  }

  /** Whether the tick may land {@code to} from {@code from}, the stored facts saying so. */
  public static boolean ticks(TaskStatus from, TaskStatus to) {
    return StatusSets.landedFrom(to).contains(from);
  }

  /**
   * What a read of the review round leads to: a red run stops it unless it died on infrastructure
   * with a retry left, a clean round is approved or reviewed, and anything else leaves the task
   * where its session has it.
   */
  public static Optional<TaskStatus> readReview(
      boolean unresolved, boolean approved, Pipeline checks, RedCause cause, boolean retryLeft) {
    return ChartTargets.readConcludes(unresolved, approved, checks, cause, retryLeft);
  }

  /** A session handed findings, an answer or a go is at work again. */
  public static TaskStatus relayed() {
    return TaskStatus.IN_PROGRESS;
  }

  /** A task resumed onto a request already open waits on that request's checks. */
  public static TaskStatus resumedOnRequest() {
    return TaskStatus.CI_POLLING;
  }

  /** A ready round whose request already holds everything waits on that request's checks. */
  public static TaskStatus readyOnShippedRequest() {
    return TaskStatus.CI_POLLING;
  }

  /**
   * Whether a report of an open request, none of whose links the repository's remote owns, ships
   * nothing.
   */
  public static boolean missedShip(TaskStatus said, boolean everyLinkForeign) {
    return everyLinkForeign && said == TaskStatus.CI_POLLING;
  }

  /** The status such a report lands on: a missed ship leaves the task where it stands. */
  public static TaskStatus landing(TaskStatus said, TaskStatus standing, boolean everyLinkForeign) {
    return missedShip(said, everyLinkForeign) ? standing : said;
  }
}
