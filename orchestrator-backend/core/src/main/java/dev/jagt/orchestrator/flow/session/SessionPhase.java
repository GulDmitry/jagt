package dev.jagt.orchestrator.flow.session;

/** The session region's states; {@link Liveness} alone derives which one a record is in. */
public enum SessionPhase {
  NONE,
  WORKING,
  IDLE,
  QUIET,
  FAILED,
  GONE;

  /** Whether an agent session is up: working, idle or quiet, not never started, failed or gone. */
  public boolean live() {
    return this == WORKING || this == IDLE || this == QUIET;
  }

  public boolean working() {
    return this == WORKING;
  }
}
