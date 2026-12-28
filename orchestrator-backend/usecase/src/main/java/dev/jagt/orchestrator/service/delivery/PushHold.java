package dev.jagt.orchestrator.service.delivery;

/** Why a session's push or code-host write may not leave now, in the words it is refused with. */
public enum PushHold {
  JAGT_SHIPS(
      "jagt refuses a push or a code-host write from here: ship.by is jagt for this task."
          + " Commit, then report CI_POLLING with no request URL; jagt pushes the branch"
          + " and opens the request."),
  UNVERIFIED(
      "jagt refuses a push or a code-host write before its verification run passed."
          + " Report REVIEW_PENDING: jagt runs the verify command, a red run comes back to"
          + " you, and a green one leads to the ship.");

  private final String reason;

  PushHold(String reason) {
    this.reason = reason;
  }

  public String reason() {
    return reason;
  }
}
