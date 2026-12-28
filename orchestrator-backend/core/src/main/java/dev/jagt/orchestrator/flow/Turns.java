package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.flow.session.StopHold;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.master.MasterRight;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.orchestrator.task.turn.Turn.Holder;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Who holds a task's turn once its status, its last report and whether jagt stopped it stand, under
 * the Master's mode and the steps kept.
 */
public final class Turns {

  private static final Map<TaskStatus, Holder> HOLDERS =
      Map.ofEntries(
          Map.entry(TaskStatus.NEW, Holder.Fixed.SESSION),
          Map.entry(TaskStatus.IN_PROGRESS, Holder.Fixed.SESSION),
          Map.entry(TaskStatus.VERIFYING, Holder.Fixed.SESSION),
          Map.entry(TaskStatus.SHIPPING, Holder.Fixed.SESSION),
          Map.entry(TaskStatus.CI_POLLING, Holder.Fixed.CI),
          Map.entry(TaskStatus.REVIEWED, Holder.Fixed.CI),
          Map.entry(TaskStatus.PLAN_PENDING, Holder.Fixed.HUMAN),
          Map.entry(TaskStatus.REVIEW_PENDING, Holder.Fixed.HUMAN),
          Map.entry(TaskStatus.CI_FAILED, Holder.Fixed.HUMAN),
          Map.entry(TaskStatus.APPROVED, Holder.Fixed.HUMAN),
          Map.entry(TaskStatus.DEPLOY_CONFLICT, Holder.Fixed.HUMAN),
          Map.entry(TaskStatus.REVERTED, Holder.Fixed.HUMAN),
          Map.entry(TaskStatus.DEPLOYED, Holder.Fixed.NOBODY),
          Map.entry(TaskStatus.DONE, Holder.Fixed.NOBODY));

  /** Red checks and a deploy conflict go back to the session where the Master acts. */
  private static final Set<TaskStatus> SESSIONS_IN_ACT =
      Set.of(TaskStatus.CI_FAILED, TaskStatus.DEPLOY_CONFLICT);

  private Turns() {}

  /**
   * A question rides on the plan or round the Master reads; elsewhere no model grants a right. A
   * check a checker reads holds it; the approval a request waits on and its checks are {@code
   * facts}.
   */
  public static Holder next(
      TaskStatus status,
      AgentReport report,
      StopHold stop,
      Map<String, CheckerPhase> checkers,
      Arbiter.Profile profile,
      Facts facts) {
    Holder standing = standing(status, stop, checkers, profile);
    if (standing != null) {
      return standing;
    }
    if (report.asks()) {
      return asked(report, profile);
    }
    Holder deploy = deploying(status, profile, facts);
    if (deploy != null) {
      return deploy;
    }
    if (status == TaskStatus.REVIEW_PENDING && report == AgentReport.NO_CHANGES) {
      return Holder.Fixed.CI;
    }
    return of(status, profile);
  }

  /** The right no one holds once a revert lands. */
  public static Optional<MasterRight> unownedOnceReverted(Arbiter.Profile profile) {
    return unowned(TaskStatus.REVERTED, profile);
  }

  /**
   * The right no one holds at {@code status}: no Master move serves it and {@code mine} keeps
   * neither of its rights, so the task stops naming it.
   */
  public static Optional<MasterRight> unowned(TaskStatus status, Arbiter.Profile profile) {
    return status == TaskStatus.REVERTED
            && profile.may(MasterRight.REVERT)
            && profile.may(MasterRight.REPLAN)
        ? Optional.of(MasterRight.REPLAN)
        : Optional.empty();
  }

  private static @Nullable Holder standing(
      TaskStatus status,
      StopHold stop,
      Map<String, CheckerPhase> checkers,
      Arbiter.Profile profile) {
    if (StageStatuses.finished(status)) {
      return Holder.Fixed.NOBODY;
    }
    if (stop != StopHold.NONE) {
      return stop == StopHold.ARBITER ? Holder.Fixed.ARBITER : Holder.Fixed.HUMAN;
    }
    Optional<String> reading = Checkers.reading(checkers);
    if (reading.isPresent()) {
      return new Holder.Role(reading.get());
    }
    return profile.reads(status) ? Holder.Fixed.ARBITER : null;
  }

  private static @Nullable Holder deploying(
      TaskStatus status, Arbiter.Profile profile, Facts facts) {
    if (facts.delivery().checksPending() && HandOverStatuses.awaitsApproval(status)) {
      return Holder.Fixed.CI;
    }
    if (!StandInStatuses.deployedByTheArbiter(status, facts.reach().requireApproval())
        || !profile.may(MasterRight.DEPLOY)
        || facts.delivery().unverified()) {
      return null;
    }
    return facts.hold().deployWithheld() ? Holder.Fixed.HUMAN : Holder.Fixed.ARBITER;
  }

  private static Holder asked(AgentReport report, Arbiter.Profile profile) {
    return report == AgentReport.QUESTION && profile.may(MasterRight.ANSWER)
        ? Holder.Fixed.ARBITER
        : Holder.Fixed.HUMAN;
  }

  private static Holder of(TaskStatus status, Arbiter.Profile profile) {
    if (SESSIONS_IN_ACT.contains(status) && profile.mode() == MasterMode.ACT) {
      return Holder.Fixed.SESSION;
    }
    if (unowned(status, profile).isPresent()) {
      return Holder.Fixed.NOBODY;
    }
    return Objects.requireNonNull(HOLDERS.get(status));
  }

  /** The digest of the last word an agent reported over MCP, what its next turn answers. */
  public static String answeredBy(TaskState task) {
    return Turn.digestOf(
        task.standing().history().reversed().stream()
            .filter(move -> move.origin() == ActionOrigin.MCP)
            .findFirst()
            .map(move -> move.status() + "\n" + (move.why() == null ? "" : move.why()))
            .orElse(""));
  }
}
