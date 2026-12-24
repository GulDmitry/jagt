package dev.jagt.orchestrator.flow.session;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.time.Duration;

/**
 * The one place a session's phase is named, a pure function of the signs the reducer stored: no
 * screen, transcript or window decides it.
 */
public final class Liveness {

  /** The cause an ended idle session carries, so a later prompt starts a fresh one. */
  public static final String IDLE_ENDED = "idle past the cache lifetime";

  private Liveness() {}

  public static SessionPhase phase(Session session) {
    Session.Halt halt = session.halt();
    if (halt != null && halt.kind() == Session.Halt.Kind.FAILED) {
      return SessionPhase.FAILED;
    }
    if (halt != null && halt.kind() == Session.Halt.Kind.GONE) {
      return SessionPhase.GONE;
    }
    if (session.quietSince() > 0) {
      return SessionPhase.QUIET;
    }
    if (halt != null) {
      return SessionPhase.IDLE;
    }
    return session.movedAt() > 0 ? SessionPhase.WORKING : SessionPhase.NONE;
  }

  /** Whether an agent session is up: working, idle or quiet, not never started, failed or gone. */
  public static boolean live(Session session) {
    return phase(session).live();
  }

  public static boolean working(Session session) {
    return phase(session) == SessionPhase.WORKING;
  }

  public static boolean gone(Session session) {
    return phase(session) == SessionPhase.GONE;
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

  /**
   * The epoch millis the session's cache goes cold: its last sign plus the lifetime, or the moment
   * jagt ended it for idling; 0 where it signed nothing or the lifetime is zero.
   */
  public static long coldAt(Session session, Duration cacheLifetime) {
    Session.Halt halt = session.halt();
    if (cacheLifetime.isZero()) {
      return 0;
    }
    if (endedIdle(session) && halt != null) {
      return halt.at();
    }
    return session.idleSince() > 0 ? session.idleSince() + cacheLifetime.toMillis() : 0;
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
   * Since when a session whose turn ended still runs its process: jagt's to nudge and relay to
   * before any human is told, a turn that ended after its own report included; 0 otherwise.
   */
  public static long wakeableSince(TaskState task) {
    return wakeable(task) ? stoppedSince(task) : 0;
  }

  private static boolean wakeable(TaskState task) {
    Session session = task.work().session();
    Session.Halt halt = session.halt();
    return phase(session) == SessionPhase.QUIET
        && halt != null
        && halt.kind() == Session.Halt.Kind.IDLE
        && Boolean.TRUE.equals(session.alive());
  }

  private static long stoppedSince(TaskState task) {
    if (idlesByDesign(task)) {
      return 0;
    }
    Session session = task.work().session();
    Session.Halt halt = session.halt();
    return switch (phase(session)) {
      case FAILED, GONE -> halt == null ? 0 : halt.at();
      case QUIET -> session.quietSince();
      case NONE, WORKING, IDLE -> 0;
    };
  }
}
