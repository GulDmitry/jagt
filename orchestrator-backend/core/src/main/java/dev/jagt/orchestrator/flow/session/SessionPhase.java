package dev.jagt.orchestrator.flow.session;

import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/** The session region's states; {@link Liveness} alone derives which one a record is in. */
public enum SessionPhase {
  NONE,
  WORKING,
  IDLE,
  QUIET,
  FAILED,
  GONE;

  private static final Map<Class<? extends SessionSign>, Edge> EDGES =
      Map.of(
          SessionSign.WorkStarted.class, Edge.anywhereTo(WORKING),
          SessionSign.Called.class, Edge.anywhereTo(WORKING),
          SessionSign.ToolUsed.class, Edge.anywhereTo(WORKING),
          SessionSign.Reported.class, Edge.anywhereStaying(),
          SessionSign.LogNamed.class, Edge.anywhereStaying(),
          SessionSign.Ended.class, Edge.anywhereTo(GONE),
          SessionSign.Restarted.class, Edge.anywhereTo(IDLE),
          SessionSign.TurnEnded.class, Edge.whereTurnOpenTo(IDLE),
          SessionSign.TurnFailed.class, Edge.whereTurnOpenOrFailedTo(FAILED));

  /** The phase of a session that signed nothing, and the one a start over returns it to. */
  public static SessionPhase initial() {
    return NONE;
  }

  /** Whether an agent session is up: working, idle or quiet, not never started, failed or gone. */
  public boolean live() {
    return this == WORKING || this == IDLE || this == QUIET;
  }

  public boolean working() {
    return this == WORKING;
  }

  /** The phase a sign of this kind leads to from here; empty where the chart has no edge. */
  public Optional<SessionPhase> after(Class<? extends SessionSign> kind) {
    Edge edge = EDGES.get(kind);
    if (edge == null) {
      throw new IllegalArgumentException(kind.getSimpleName());
    }
    return edge.from().test(this) ? Optional.of(edge.to().apply(this)) : Optional.empty();
  }

  /** The phase a read leads to: gone where no process runs, quiet once a turn has ended. */
  public SessionPhase afterRead(boolean processGone) {
    if (processGone) {
      return GONE;
    }
    return turnOpen() ? QUIET : this;
  }

  private boolean turnOpen() {
    return this == NONE || live();
  }

  private record Edge(Predicate<SessionPhase> from, UnaryOperator<SessionPhase> to) {

    static Edge anywhereTo(SessionPhase target) {
      return new Edge(_ -> true, _ -> target);
    }

    static Edge anywhereStaying() {
      return new Edge(_ -> true, UnaryOperator.identity());
    }

    static Edge whereTurnOpenTo(SessionPhase target) {
      return new Edge(SessionPhase::turnOpen, _ -> target);
    }

    static Edge whereTurnOpenOrFailedTo(SessionPhase target) {
      return new Edge(phase -> phase.turnOpen() || phase == FAILED, _ -> target);
    }
  }
}
