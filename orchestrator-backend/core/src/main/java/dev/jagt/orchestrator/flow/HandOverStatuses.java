package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.task.TaskStatus.CI_FAILED;
import static dev.jagt.orchestrator.task.TaskStatus.CI_POLLING;
import static dev.jagt.orchestrator.task.TaskStatus.DEPLOYED;
import static dev.jagt.orchestrator.task.TaskStatus.DEPLOY_CONFLICT;
import static dev.jagt.orchestrator.task.TaskStatus.REVIEWED;
import static dev.jagt.orchestrator.task.TaskStatus.REVIEW_PENDING;
import static dev.jagt.orchestrator.task.TaskStatus.SHIPPING;

import dev.jagt.orchestrator.task.TaskStatus;
import java.util.EnumSet;
import java.util.Set;

/** The predicates naming who holds a task once its agent handed it over. */
public final class HandOverStatuses {

  private static final Set<TaskStatus> OUT_FOR_REVIEW = EnumSet.of(CI_POLLING, REVIEWED);

  private static final Set<TaskStatus> HANDED_BACK = EnumSet.of(REVIEW_PENDING, CI_FAILED);

  private static final Set<TaskStatus> AWAITING_ORDER = EnumSet.of(SHIPPING, DEPLOY_CONFLICT);

  private static final Set<TaskStatus> HANDED_OVER =
      StatusSets.union(StatusSets.WAITING_DEPLOY, DEPLOYED);

  private HandOverStatuses() {}

  /**
   * A round is out with the reviewers, so only the code host moves it on. NOT what the unattended
   * poll watches, which is an open request whatever the status.
   */
  public static boolean outForReview(TaskStatus status) {
    return OUT_FOR_REVIEW.contains(status);
  }

  /**
   * A status a session hands control back with: news to the human, and where its drafted replies
   * wait.
   */
  public static boolean handsBack(TaskStatus status) {
    return HANDED_BACK.contains(status);
  }

  /**
   * Waiting on an instruction jagt relayed, which nothing else written to the session may replace.
   */
  public static boolean awaitsItsInstruction(TaskStatus status) {
    return AWAITING_ORDER.contains(status);
  }

  /** Read and green, with only the approval or the deploy still to come. */
  public static boolean awaitsApproval(TaskStatus status) {
    return StatusSets.WAITING_DEPLOY.contains(status);
  }

  /**
   * Whether the task's next step waits on the host's checks, so a red or green read can move it.
   */
  public static boolean waitsOnTheHost(TaskStatus status) {
    return StatusSets.WAITING_ON_HOST.contains(status);
  }

  /**
   * Whether the work has left the worktree, which is the only point a tracker's word can end the
   * task.
   */
  public static boolean handedOver(TaskStatus status) {
    return HANDED_OVER.contains(status);
  }
}
