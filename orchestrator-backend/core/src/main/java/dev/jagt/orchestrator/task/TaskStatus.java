package dev.jagt.orchestrator.task;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum TaskStatus {
  NEW("starting"),
  PLAN_PENDING("plan waiting"),
  IN_PROGRESS("agent working"),
  VERIFYING("verifying"),
  REVIEW_PENDING("not shipped"),
  SHIPPING("pushing"),
  CI_POLLING("out for review"),
  CI_FAILED("checks failed"),
  REVIEWED("awaiting approval"),
  APPROVED("approved"),
  DEPLOY_CONFLICT("deploy conflict"),
  DEPLOYED("deployed"),
  REVERTED("reverted"),
  DONE("done");

  /**
   * The enum name is the wire value; this is the same status in words, naming a STATE rather than a
   * next move.
   */
  private final String label;

  public String label() {
    return label;
  }

  /** The task has not begun its work. */
  public boolean starting() {
    return this == NEW;
  }

  /** The agent is working on the change. */
  public boolean inProgress() {
    return this == IN_PROGRESS;
  }

  /** The agent is shipping the change. */
  public boolean shipping() {
    return this == SHIPPING;
  }

  /** The agent has handed the change over and the review is the next step. */
  public boolean awaitsReview() {
    return this == REVIEW_PENDING;
  }

  /** A plan waiting to be read, rather than a round of code. */
  public boolean holdsPlan() {
    return this == PLAN_PENDING;
  }

  /** Out for review: every entry into this status is one round of the change. */
  public boolean pollingCi() {
    return this == CI_POLLING;
  }

  /** Deployed, reverted or closed, so nothing more is spent on the task. */
  public boolean landed() {
    return this == DEPLOYED || this == REVERTED || this == DONE;
  }

  /** A reviewer accepted the change. */
  public boolean approved() {
    return this == APPROVED;
  }

  /** The change is live on the deploy branch. */
  public boolean deployed() {
    return this == DEPLOYED;
  }

  /** Live on the deploy branch, so its session checks the change where it landed. */
  public boolean checkedWhereItLanded() {
    return this == DEPLOYED;
  }

  /** Handed back as a deploy conflict, which a pipeline read on the deploy branch may still end. */
  public boolean deployConflicted() {
    return this == DEPLOY_CONFLICT;
  }
}
