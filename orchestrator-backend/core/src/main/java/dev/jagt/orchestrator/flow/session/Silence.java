package dev.jagt.orchestrator.flow.session;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import org.jspecify.annotations.Nullable;

/** What a session's silence says, read from the phase {@link Liveness} names. */
public final class Silence {

  private Silence() {}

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
    return Liveness.phase(session) == SessionPhase.QUIET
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
    return switch (Liveness.phase(session)) {
      case FAILED, GONE -> halt == null ? 0 : halt.at();
      case QUIET -> session.quietSince();
      case NONE, WORKING, IDLE -> 0;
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
    return !signedSince && !Liveness.working(session) && now - turn.since() >= startGraceMs;
  }

  public static boolean silent(TaskState task) {
    return silentSince(task) > 0;
  }

  private static String quietWhileRunning(Session session) {
    Session.Command command = session.command();
    return command == null
        ? "no sign of life, process running"
        : "%s has run %d min with no sign of life"
            .formatted(command.executable(), (session.quietSince() - command.startedAt()) / 60_000);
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
      return running ? quietWhileRunning(session) : null;
    }
    String cause = halt.cause();
    return switch (halt.kind()) {
      case GONE -> cause == null ? "the session ended" : "the session ended: " + cause;
      case FAILED -> cause == null ? "its turn failed" : "its turn failed: " + cause;
      case IDLE -> "its turn ended and nothing has moved since";
    };
  }
}
