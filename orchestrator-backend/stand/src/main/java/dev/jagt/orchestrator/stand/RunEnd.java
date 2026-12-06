package dev.jagt.orchestrator.stand;

import java.time.Duration;

final class RunEnd {

  static final Duration QUIET = Duration.ofSeconds(60);
  static final Duration SETTLED = Duration.ofSeconds(3);
  static final Duration HELD = Duration.ofMinutes(10);

  private final StandMode mode;
  private final boolean expectsConflict;
  private final boolean conflictStepComes;

  RunEnd(StandMode mode, boolean expectsConflict, boolean conflictStepComes) {
    this.mode = mode;
    this.expectsConflict = expectsConflict;
    this.conflictStepComes = conflictStepComes;
  }

  boolean held(Timeline timeline, boolean nothingToPress) {
    if (!"YOU".equals(timeline.latest().lastOwner())) {
      return false;
    }
    if (expectsConflict
        && "DEPLOY_CONFLICT".equals(timeline.latest().lastStatus())
        && conflictStepArrived(timeline)) {
      return true;
    }
    return (mode.humanEndsTheRun() && nothingToPress && timeline.stalledFor(QUIET))
        || timeline.stalledFor(HELD);
  }

  private boolean conflictStepArrived(Timeline timeline) {
    return !conflictStepComes
        || timeline.relays().relayed("conflict")
        || timeline.stalledFor(QUIET);
  }

  boolean reached(boolean untilReached, boolean eventsPending, Timeline timeline) {
    return untilReached && (!eventsPending || timeline.stalledFor(QUIET));
  }

  boolean waitingReviewer(boolean sweepsWaiting, Timeline timeline) {
    return sweepsWaiting && timeline.stalledFor(SETTLED);
  }
}
