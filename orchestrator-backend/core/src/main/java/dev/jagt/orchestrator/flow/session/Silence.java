package dev.jagt.orchestrator.flow.session;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.Turn;
import org.jspecify.annotations.Nullable;

/** What a session's silence says, read from the phase {@link Liveness} names. */
public final class Silence {

  private Silence() {}

  /**
   * {@link Liveness#silentSince}, but 0 where the wait follows a question the agent itself asked.
   */
  public static long silentSinceUnasked(TaskState task) {
    long since = Liveness.silentSince(task);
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
    return Liveness.silentSince(task) > 0;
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
