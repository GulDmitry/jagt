package dev.jagt.orchestrator.flow.capability;

import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.session.StopHold;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import lombok.AccessLevel;
import lombok.With;
import org.jspecify.annotations.Nullable;

/** What a rule may ask about a task besides its status. */
@With
public record Facts(
    Delivery delivery,
    Hold hold,
    Workspace workspace,
    Reach reach,
    @With(AccessLevel.NONE) Posts posts) {

  public static Facts defaults() {
    return new Facts(
        Delivery.defaults(),
        Hold.defaults(),
        Workspace.defaults(),
        Reach.defaults(),
        Posts.defaults());
  }

  /**
   * The stop standing lifts as a failure repeated and the session's ladder has a model above the
   * one it runs on: its lift starts the session on that model.
   */
  public static boolean liftsOnNextTier(TaskState task) {
    TaskStop stop = task.work().stop();
    return stop != null
        && stop.liftsAs() == TaskStop.Trigger.UNCHANGED_FAILURE
        && task.work().tier() != null
        && task.work().tier().higher();
  }

  /** A recorded merge is one no revert has taken out yet. */
  public static boolean deployLive(TaskState task) {
    return task.work().deploymentOrNone().live();
  }

  /** Whether the conflict the task stands in is a revert's. */
  public static boolean revertConflicted(TaskState task) {
    return task.work()
        .currentConflict(task.standing())
        .filter(conflict -> conflict.cause() == Deployment.Cause.REVERT)
        .isPresent();
  }

  /**
   * The stored checks read green on the request's head, or the host listed none there, and no read
   * since failed.
   */
  public static boolean checksGreen(TaskState task) {
    Pipeline read = Pipeline.of(task.checks().read());
    return !task.checks().unread() && (read == Pipeline.GREEN || read == Pipeline.NONE);
  }

  /**
   * Checks nobody ran stand on the task: the session named some, no pipeline read green since, and
   * nothing is live.
   */
  public static boolean unverifiedStands(TaskState task) {
    return !task.checks().unverified().isEmpty()
        && Pipeline.of(task.checks().read()) != Pipeline.GREEN
        && !deployLive(task);
  }

  /** A hand-back that changed nothing and has no request to carry: ship would find nothing. */
  public static boolean nothingToShip(TaskState task) {
    return task.standing().status() == TaskStatus.REVIEW_PENDING
        && task.standing().report() == AgentReport.NO_CHANGES
        && !task.placement().hasReviewRequest();
  }

  public static Facts projected(TaskState task) {
    return new Facts(
        Delivery.defaults()
            .withHasReviewRequest(task.placement().hasReviewRequest())
            .withLiveDeploy(deployLive(task))
            .withRequestMerged(task.placement().requestsMerged())
            .withRevertConflict(revertConflicted(task))
            .withChecksGreen(checksGreen(task))
            .withUnverified(unverifiedStands(task)),
        Hold.defaults()
            .withStopped(task.work().stopped())
            .withPaused(task.work().paused())
            .withPlanClosed(task.gate().planGate().closed())
            .withDeployWithheld(task.ticket().withholds(TaskAction.DEPLOY.id()))
            .withStopIsTheArbiters(StopHold.mayBeLifted(task) && !StopHold.asked(task)),
        Workspace.defaults()
            .withGitStateChanged(task.gate().gitStateChanged())
            .withRepoRequested(task.work().asksForRepository())
            .withSeveralRepos(task.repos().size() > 1)
            .withNothingToShip(nothingToShip(task)),
        Reach.defaults(),
        Posts.defaults().withDrafted(task.ticket().hasDraft()));
  }

  @With
  public record Delivery(
      boolean hasReviewRequest,
      boolean requestMerged,
      boolean liveDeploy,
      boolean revertConflict,
      boolean shippedNoRequest,
      boolean checksGreen,
      boolean unverified,
      BooleanSupplier mergedNow) {

    public static Delivery defaults() {
      return new Delivery(false, false, false, false, false, false, false, () -> false);
    }

    public boolean checksPending() {
      return hasReviewRequest && !checksGreen;
    }
  }

  /**
   * {@code agentLive} is a supplier because answering it costs a process probe: a projection buil
   * for every row of a dashboard passes one that says no, while the gate that is about to ac passes
   * the real thing. One rule, two prices.
   */
  @With
  public record Hold(
      boolean stopped,
      boolean paused,
      boolean stopIsTheArbiters,
      boolean planClosed,
      boolean deployWithheld,
      BooleanSupplier agentLive) {

    public static Hold defaults() {
      return new Hold(false, false, false, false, false, () -> false);
    }
  }

  @With
  public record Workspace(
      boolean gitStateChanged,
      boolean repoRequested,
      boolean severalRepos,
      boolean unshipped,
      boolean nothingToShip,
      Supplier<Optional<String>> distrust,
      Supplier<Optional<String>> findingsOpen) {

    public static Workspace defaults() {
      return new Workspace(false, false, false, false, false, Optional::empty, Optional::empty);
    }
  }

  /**
   * What the configuration lets jagt offer, whatever the task is; {@code sessionHeld} is why the
   * task's session cannot start, null where nothing holds it; {@code waitsOn} is the lost reach of
   * its code host that holds its ship, sweep or deploy, null where none does; {@code undeployable}
   * is that no open request of the task names a deploy branch.
   */
  @With
  public record Reach(
      boolean scenarios,
      boolean shellEscape,
      boolean requireApproval,
      boolean undeployable,
      @Nullable String sessionHeld,
      @Nullable String waitsOn,
      Host host) {

    public static Reach defaults() {
      return new Reach(false, false, false, false, null, null, Host.defaults());
    }
  }

  /** What the task keeps of its tracker writes: {@code drafted} is that one waits for a person. */
  @With
  public record Posts(boolean drafted) {

    public static Posts defaults() {
      return new Posts(false);
    }
  }

  /** Which host pieces this machine has: a verb needing one it lacks is not offered. */
  public record Host(boolean terminal, boolean editor) {

    public static Host defaults() {
      return new Host(true, true);
    }
  }
}
