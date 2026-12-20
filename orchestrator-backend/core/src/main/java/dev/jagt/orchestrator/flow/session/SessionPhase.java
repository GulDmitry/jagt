package dev.jagt.orchestrator.flow.session;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import java.time.Duration;
import org.jspecify.annotations.Nullable;

/** The session region's states, each decided from the record alone. */
public enum SessionPhase {
  NONE,
  WORKING,
  IDLE,
  QUIET,
  FAILED,
  GONE;

  /** The cause an ended idle session carries, so a later prompt starts a fresh one. */
  public static final String IDLE_ENDED = "idle past the cache lifetime";

  /** Whether an agent session is up: working, idle or quiet, not never started, failed or gone. */
  public boolean live() {
    return this == WORKING || this == IDLE || this == QUIET;
  }

  public static SessionPhase of(Session session) {
    Session.Halt halt = session.halt();
    if (halt != null && halt.kind() == Session.Halt.Kind.FAILED) {
      return FAILED;
    }
    if (halt != null && halt.kind() == Session.Halt.Kind.GONE) {
      return GONE;
    }
    if (session.quietSince() > 0) {
      return QUIET;
    }
    if (halt != null) {
      return IDLE;
    }
    return session.movedAt() > 0 ? WORKING : NONE;
  }

  /**
   * Whether the session's last sign, in any phase, is past the cache lifetime, or jagt ended it for
   * being so; false where it signed nothing.
   */
  public static boolean cold(Session session, AgentTranscript runtime, Duration cacheLifetime) {
    long lastSign = session.idleSince();
    return endedIdle(session)
        || (lastSign > 0 && runtime.pastCacheLifetime(lastSign, cacheLifetime));
  }

  private static boolean endedIdle(Session session) {
    Session.Halt halt = session.halt();
    return halt != null && halt.kind() == Session.Halt.Kind.GONE && IDLE_ENDED.equals(halt.cause());
  }

  /** Whether the task's status stands idle by design: not watched, or the agent reported WAIT. */
  public static boolean idlesByDesign(TaskState task) {
    return !StageStatuses.watched(task.standing().status())
        || task.standing().report() == AgentReport.WAIT;
  }

  /**
   * Since when an agent that should be working has stopped and a human is owed the word, or 0 where
   * it has not, where its status idles by design, or where jagt is still to wake it.
   */
  public static long silentSince(TaskState task) {
    return wakeable(task) ? 0 : stoppedSince(task);
  }

  /**
   * Since when a session whose turn ended with no report still runs its process: jagt's to nudge
   * and relay to before any human is told; 0 otherwise, a turn that ended after its own report
   * included.
   */
  public static long wakeableSince(TaskState task) {
    return wakeable(task) ? stoppedSince(task) : 0;
  }

  private static boolean wakeable(TaskState task) {
    Session session = task.work().session();
    Session.Halt halt = session.halt();
    return of(session) == QUIET
        && halt != null
        && halt.kind() == Session.Halt.Kind.IDLE
        && endedUnreportedAndRunning(session, halt.at());
  }

  private static boolean endedUnreportedAndRunning(Session session, long turnEnd) {
    return Boolean.TRUE.equals(session.alive()) && !reportedBefore(session, turnEnd);
  }

  private static boolean reportedBefore(Session session, long turnEnd) {
    return session.workStartedAt() > 0
        && session.reportedAt() >= session.workStartedAt()
        && turnEnd >= session.reportedAt();
  }

  private static long stoppedSince(TaskState task) {
    if (idlesByDesign(task)) {
      return 0;
    }
    Session session = task.work().session();
    Session.Halt halt = session.halt();
    return switch (of(session)) {
      case FAILED, GONE -> halt == null ? 0 : halt.at();
      case QUIET -> session.quietSince();
      default -> 0;
    };
  }

  /** {@link #silentSince}, but 0 where the wait follows a question the agent itself asked. */
  public static long silentSinceUnasked(TaskState task) {
    long since = silentSince(task);
    Session.Halt halt = task.work().session().halt();
    boolean asking =
        task.standing().report().asks() && (halt == null || halt.kind() == Session.Halt.Kind.IDLE);
    return asking ? 0 : since;
  }

  /**
   * Whether the session ended {@code turn} without a report: it halted or fell quiet after the turn
   * opened, or signed nothing since and was not working once {@code startGraceMs} passed.
   */
  public static boolean endedTurn(Session session, Turn turn, long startGraceMs, long now) {
    Session.Halt halt = session.halt();
    if ((halt != null && halt.at() > turn.since()) || session.quietSince() > turn.since()) {
      return true;
    }
    boolean signedSince = session.movedAt() > turn.since();
    return !signedSince && of(session) != WORKING && now - turn.since() >= startGraceMs;
  }

  public static boolean silent(TaskState task) {
    return silentSince(task) > 0;
  }

  /**
   * The words a human is owed for the silence, or null where the session said nothing and the
   * surface speaks for itself.
   */
  public static @Nullable String silentBecause(TaskState task) {
    Session session = task.work().session();
    Session.Halt halt = session.halt();
    if (!silent(task)) {
      return null;
    }
    boolean running = Boolean.TRUE.equals(session.alive());
    if (halt == null) {
      return running ? "no sign of life, process running" : null;
    }
    String cause = halt.cause();
    return switch (halt.kind()) {
      case GONE -> cause == null ? "the session ended" : "the session ended: " + cause;
      case FAILED -> cause == null ? "its turn failed" : "its turn failed: " + cause;
      case IDLE -> "its turn ended and nothing has moved since";
    };
  }
}
