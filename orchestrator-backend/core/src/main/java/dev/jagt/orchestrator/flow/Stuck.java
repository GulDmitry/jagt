package dev.jagt.orchestrator.flow;

/** A task no clock, no session and no stop accounts for: the clock it stands past, and why. */
public record Stuck(Reason reason, String ceiling) {

  /** The ceiling's name where the status has none. */
  public static final String NO_CEILING_NAME = "NONE";

  public enum Reason {
    /** The session it waits on does not run, and its turn's beat was never stamped. */
    NO_SESSION,
    /** No step in flight and nobody holding the turn: no clock exists for it. */
    NO_CEILING,
    /** A step in flight past its budget with no beat for its row to act on. */
    NO_EXIT
  }
}
