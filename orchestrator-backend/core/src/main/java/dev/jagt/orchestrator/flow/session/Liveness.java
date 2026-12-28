package dev.jagt.orchestrator.flow.session;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.task.session.Session;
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
   * jagt ended it for idling; 0 where it signed nothing or the runtime's cache never expires.
   */
  public static long coldAt(Session session, AgentTranscript runtime, Duration cacheLifetime) {
    Session.Halt halt = session.halt();
    if (!runtime.cacheExpires(cacheLifetime)) {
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
}
