package dev.jagt.orchestrator.job.refine.proposal;

/**
 * What happened to a class's proposal, as its ledger keeps it: {@code detail} names the request,
 * {@code reason} is what the human wrote on a request closed unmerged, else blank.
 */
public record ClassEvent(String key, Kind kind, long at, String detail, String reason) {

  /** An event with no human reason. */
  public ClassEvent(String key, Kind kind, long at, String detail) {
    this(key, kind, at, detail, "");
  }

  public ClassEvent {
    reason = reason == null ? "" : reason;
  }

  /** The states a request puts its class in; none yet is the class {@code watching}. */
  public enum Kind {
    PROPOSED,
    ACCEPTED,
    REJECTED,
    /**
     * A request proposing the removal of the class's accepted fix is open; {@code detail} names it.
     */
    REMOVAL,
    /** The removal request was merged: the fix is gone; {@code detail} names the request. */
    REMOVED,
    /** The removal request was closed unmerged: the fix stays; {@code detail} names it. */
    KEPT
  }
}
