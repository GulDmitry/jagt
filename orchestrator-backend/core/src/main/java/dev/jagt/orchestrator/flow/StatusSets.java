package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.task.TaskStatus.APPROVED;
import static dev.jagt.orchestrator.task.TaskStatus.CI_FAILED;
import static dev.jagt.orchestrator.task.TaskStatus.CI_POLLING;
import static dev.jagt.orchestrator.task.TaskStatus.DEPLOY_CONFLICT;
import static dev.jagt.orchestrator.task.TaskStatus.DONE;
import static dev.jagt.orchestrator.task.TaskStatus.IN_PROGRESS;
import static dev.jagt.orchestrator.task.TaskStatus.NEW;
import static dev.jagt.orchestrator.task.TaskStatus.PLAN_PENDING;
import static dev.jagt.orchestrator.task.TaskStatus.REVERTED;
import static dev.jagt.orchestrator.task.TaskStatus.REVIEWED;
import static dev.jagt.orchestrator.task.TaskStatus.REVIEW_PENDING;
import static dev.jagt.orchestrator.task.TaskStatus.SHIPPING;

import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.EnumSet;
import java.util.Set;

/** The statuses each rule of the chart names, and the predicates over them. */
public final class StatusSets {

  static final Set<TaskStatus> OPEN = EnumSet.complementOf(EnumSet.of(DONE));

  static final Set<TaskStatus> HELD = EnumSet.of(REVERTED, DEPLOY_CONFLICT);

  static final Set<TaskStatus> REPORTED =
      EnumSet.of(PLAN_PENDING, IN_PROGRESS, SHIPPING, REVIEW_PENDING, CI_FAILED, CI_POLLING);

  static final Set<TaskStatus> BEFORE_THE_CODE = EnumSet.of(NEW, PLAN_PENDING, IN_PROGRESS);

  static final Set<TaskStatus> HANDED_ON =
      EnumSet.of(SHIPPING, REVIEW_PENDING, CI_FAILED, CI_POLLING);

  static final Set<TaskStatus> BEFORE_VERDICT =
      EnumSet.of(NEW, IN_PROGRESS, SHIPPING, REVIEW_PENDING, CI_POLLING, CI_FAILED);

  static final Set<TaskStatus> WAITING_DEPLOY = EnumSet.of(REVIEWED, APPROVED);

  static final Set<TaskStatus> WAITING_ON_HOST = union(WAITING_DEPLOY, CI_POLLING);

  static final Set<TaskStatus> READ = union(WAITING_DEPLOY, CI_FAILED);

  static final Set<TaskStatus> LANDED_FROM = union(union(WAITING_ON_HOST, CI_FAILED), IN_PROGRESS);

  static final Set<AgentReport> STANDING_READ =
      EnumSet.of(AgentReport.QUESTION, AgentReport.PERMISSION);

  private StatusSets() {}

  /** Whether a task in {@code status} has left the session's hands for review or the host. */
  public static boolean leftTheSession(TaskStatus status) {
    return status == REVIEW_PENDING || status == CI_POLLING;
  }

  /** Where the tick lands {@code to} from: red checks move only a task waiting on the host. */
  static Set<TaskStatus> landedFrom(TaskStatus to) {
    Set<TaskStatus> from = EnumSet.copyOf(to == CI_FAILED ? WAITING_ON_HOST : LANDED_FROM);
    from.remove(to);
    return READ.contains(to) ? from : EnumSet.noneOf(TaskStatus.class);
  }

  /**
   * Whether a report leaves the task's line alone, a question aside: the status's own fact is the
   * human's.
   */
  public static boolean holdsItsLine(TaskStatus status) {
    return HELD.contains(status);
  }

  /** A round read that found the request approved. */
  public static boolean approved(TaskStatus read) {
    return read == APPROVED;
  }

  /** A round read that found nothing unresolved and the checks green, with no approval yet. */
  public static boolean reviewed(TaskStatus read) {
    return read == REVIEWED;
  }

  static boolean standsThroughRead(AgentReport report) {
    return STANDING_READ.contains(report);
  }

  static Set<TaskStatus> union(Set<TaskStatus> base, TaskStatus extra) {
    Set<TaskStatus> all = EnumSet.copyOf(base);
    all.add(extra);
    return all;
  }
}
