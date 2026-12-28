package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Optional;

/** What a task may report and where a report lands it, answered by the task chart alone. */
public final class ReportRules {

  private final TaskChart chart;

  public ReportRules(TaskChart chart) {
    this.chart = chart;
  }

  /** The same question with the status the task is IN. */
  public boolean reportable(TaskStatus from, TaskStatus to) {
    return refusedReport(from, to).isEmpty();
  }

  /**
   * Why a task in {@code from} may not report {@code to}, or empty when it may. Two reports are not
   * source-agnostic: CI_POLLING says "a request is open and waiting", which for a task the review
   * has already passed drags it backwards and re-arms the unattended poll; REVERTED is a record no
   * agent may erase.
   */
  public Optional<String> refusedReport(TaskStatus from, TaskStatus to) {
    if (!ReportLandings.reportable(to)) {
      return Optional.of(to + " is jagt's to set, not a task's to report");
    }
    if (chart.land(from, new TaskMove.Reported(to, false)).isPresent()) {
      return Optional.empty();
    }
    if (to == TaskStatus.PLAN_PENDING) {
      return Optional.of(
          to
              + " cannot be reported by a task that is already "
              + from
              + " — a plan is what comes before the code, not after it"
              + (from == TaskStatus.VERIFYING
                  ? "; report IN_PROGRESS first, then PLAN_PENDING with the new probes"
                  : ""));
    }
    return Optional.of(
        to
            + " cannot be reported by a task that is already "
            + from
            + " — that would take it backwards and start polling finished work");
  }

  /**
   * As {@link #refusedReport(TaskStatus, TaskStatus)}, for what the report means (a question ends
   * the round) and the plan gate: a hand-back or a ship is the code done, which a closed gate has
   * not seen.
   */
  public Optional<String> refusedReport(
      TaskStatus from, TaskStatus to, AgentReport means, PlanGate plan) {
    if (plan.closed()
        && refusedReport(from, to).isEmpty()
        && chart.land(from, plan, new TaskMove.Reported(to, false)).isEmpty()) {
      return Optional.of(
          to
              + " cannot be reported while the plan is not approved — report PLAN_PENDING with"
              + " the plan, or IN_PROGRESS with outcome=no_plan");
    }
    if (from == TaskStatus.CI_POLLING && to == TaskStatus.CI_POLLING && means.asks()) {
      return Optional.of(
          "a question cannot be reported while the task stands at CI_POLLING"
              + " — report REVIEW_PENDING with your question");
    }
    return refusedReport(from, to);
  }

  /**
   * The status a report actually lands on. A task at REVERTED KEEPS it: what came back out of a
   * shared branch is a human's to move on from; one at DEPLOY_CONFLICT keeps it until the deploy
   * finishes. The report is ACCEPTED rather than refused — an agent's protocol is to keep saying
   * what it is doing, and a status it cannot report is a session whose every call errors. Such a
   * status keeps its line too ({@link StatusSets#holdsItsLine}).
   */
  public TaskStatus reported(TaskStatus from, TaskStatus to) {
    return reported(from, to, false);
  }

  /**
   * The same, told whether this project still owes a verification run. A hand-back waits at
   * VERIFYING until jagt has run the project's own command, so a human never opens a red tree.
   */
  public TaskStatus reported(TaskStatus from, TaskStatus to, boolean verificationOwed) {
    return chart.land(from, new TaskMove.Reported(to, verificationOwed)).orElse(to);
  }

  /**
   * Whether a push from {@code from} would leave before a passed verification run: one is running,
   * or the ship it leads to would wait at VERIFYING.
   */
  public boolean pushOwesVerification(TaskStatus from, boolean verificationOwed) {
    return from == TaskStatus.VERIFYING
        || reported(from, TaskStatus.SHIPPING, verificationOwed) == TaskStatus.VERIFYING;
  }

  /** A verified hand-back reaches the human; a failed one goes back to its session. */
  public TaskStatus verified(boolean passed) {
    return chart.land(TaskStatus.VERIFYING, new TaskMove.Verified(passed)).orElseThrow();
  }
}
