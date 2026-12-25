package dev.jagt.orchestrator.flow.session;

import dev.jagt.orchestrator.task.session.Session;
import org.jspecify.annotations.Nullable;

/**
 * What a session did, as data, stamped with the moment it arrived; {@link TaskReducer} is the one
 * place that records it. Signs of one instant tie by {@link TieRank}, never by arrival.
 */
public sealed interface SessionSign {

  Session applyTo(Session session, long now);

  private static boolean older(Session session, long now, boolean tieKeepsHalt) {
    Session.Halt halt = session.halt();
    return halt != null && (tieKeepsHalt ? now <= halt.at() : now < halt.at());
  }

  private static Session alive(Session session, long now) {
    return session.withHalt(null).withQuietSince(0).withMovedAt(Math.max(session.movedAt(), now));
  }

  private static Session halted(Session session, Session.Halt halt, long now) {
    return TieRank.of(halt).outranksStanding(session, now)
        ? session.withHalt(halt).withQuietSince(0).withMovedAt(Math.max(session.movedAt(), now))
        : session;
  }

  /**
   * What stands on a session at one instant, in the order that decides a tie: a sign of the same
   * instant changes the standing one only where it ranks no lower, so arrival never decides.
   */
  enum TieRank {
    NONE,
    TURN_ENDED,
    TURN_FAILED,
    WORK_STARTED,
    ENDED,
    RESTARTED;

    /**
     * The rank of what the session holds at {@code now}; a halt of an earlier instant holds none.
     */
    static TieRank standing(Session session, long now) {
      Session.Halt halt = session.halt();
      if (halt != null && halt.at() == now) {
        return of(halt);
      }
      return halt == null && session.workStartedAt() == now ? WORK_STARTED : NONE;
    }

    /** A restart is the one idle halt that names its cause. */
    static TieRank of(Session.Halt halt) {
      return switch (halt.kind()) {
        case GONE -> ENDED;
        case FAILED -> TURN_FAILED;
        case IDLE -> halt.cause() == null ? TURN_ENDED : RESTARTED;
      };
    }

    boolean outranksStanding(Session session, long now) {
      return compareTo(standing(session, now)) >= 0;
    }
  }

  record WorkStarted() implements SessionSign {
    @Override
    public Session applyTo(Session session, long now) {
      if (older(session, now, false)) {
        return session;
      }
      Session started = session.withWorkStartedAt(now).withAskedAt(0);
      return TieRank.WORK_STARTED.outranksStanding(session, now)
          ? alive(started, now)
          : started.withMovedAt(Math.max(session.movedAt(), now));
    }
  }

  record Called() implements SessionSign {
    @Override
    public Session applyTo(Session session, long now) {
      return older(session, now, true) ? session : alive(session, now);
    }
  }

  record ToolUsed() implements SessionSign {
    @Override
    public Session applyTo(Session session, long now) {
      return older(session, now, true) ? session : alive(session, now);
    }
  }

  record LogNamed(String log) implements SessionSign {
    @Override
    public Session applyTo(Session session, long now) {
      return session.withLog(log);
    }
  }

  record Reported() implements SessionSign {
    @Override
    public Session applyTo(Session session, long now) {
      return session.withReportedAt(now).withAskedAt(0);
    }
  }

  /**
   * The session cannot go on until a human answers, as its harness or its window shows rather than
   * as it said.
   */
  record Asked(@Nullable String cause, Channel channel) implements SessionSign {

    @Override
    public Session applyTo(Session session, long now) {
      return session.hasStampedAsk() ? session : session.withAskedAt(now);
    }

    public enum Channel {
      HOOK,
      SCREEN
    }
  }

  record TurnEnded(@Nullable String log) implements SessionSign {
    @Override
    public Session applyTo(Session session, long now) {
      return halted(session, new Session.Halt(Session.Halt.Kind.IDLE, now, null), now)
          .withLog(log == null ? session.log() : log);
    }
  }

  record TurnFailed(@Nullable String cause) implements SessionSign {
    @Override
    public Session applyTo(Session session, long now) {
      return halted(session, new Session.Halt(Session.Halt.Kind.FAILED, now, cause), now);
    }
  }

  /**
   * An end sign carries no start to compare, so one before the first read can only be the replaced
   * CLI's.
   */
  record Ended(@Nullable String reason) implements SessionSign {
    @Override
    public Session applyTo(Session session, long now) {
      if (session.awaitingFirstRead()) {
        return session;
      }
      return halted(session, new Session.Halt(Session.Halt.Kind.GONE, now, reason), now);
    }
  }

  /**
   * The session lives on in a fresh start of the same CLI: its earlier failure or end no longer
   * holds.
   */
  record Restarted(String reason) implements SessionSign {
    @Override
    public Session applyTo(Session session, long now) {
      return halted(session, new Session.Halt(Session.Halt.Kind.IDLE, now, reason), now);
    }
  }

  /**
   * What a look at the session found, with the signs that need no hook: the window's last print,
   * the file the session appends to, and the task's own last activity. The window is {@code UNREAD}
   * where it was not asked. A halt older than a later sign is dropped; output alone never undoes a
   * halt, a repaint prints too; a running agent process ends an end. A window holding no agent
   * process ends the session, its reason what the agent printed on the way out. A command in flight
   * is work: no quiet counts while it runs, and the clock counts from its exit.
   */
  record Read(
      Session.Window.State window,
      long printedAt,
      long logAt,
      long activeAt,
      long staleAfter,
      @Nullable String exitTail,
      @Nullable Running running)
      implements SessionSign {

    private Session.@Nullable Halt standing(Session.@Nullable Halt halt, long later, long now) {
      if (halt == null || halt.at() < later) {
        return null;
      }
      boolean ranAgain =
          halt.kind() == Session.Halt.Kind.GONE
              && window == Session.Window.State.RUNNING
              && now > halt.at();
      return ranAgain ? null : halt;
    }

    private boolean startGap(Session held) {
      return window == Session.Window.State.MISSING && held.awaitingFirstRead();
    }

    public boolean processGone() {
      return window == Session.Window.State.DEAD_SHELL || window == Session.Window.State.MISSING;
    }

    @Override
    public Session applyTo(Session held, long now) {
      Session session = commandEnded(held.readAt(now), now);
      if (startGap(held)) {
        return session;
      }
      long later = Math.max(session.movedAt(), Math.max(logAt, activeAt));
      Session.Halt halt = standing(session.halt(), later, now);
      if (processGone()) {
        return session
            .withHalt(goneHalt(halt, now))
            .withQuietSince(0)
            .withCommand(null)
            .withWindow(windowAfter(session, now));
      }
      long quiet = quietOf(session, halt, later, now);
      return session
          .withHalt(halt)
          .withQuietSince(quiet)
          .withCommand(commandAfter(session, halt))
          .withWindow(windowAfter(session, now));
    }

    /** Its exit is a sign of life, seen by the first read that finds it gone. */
    private Session commandEnded(Session session, long now) {
      boolean ended =
          session.command() != null && running == null && window == Session.Window.State.RUNNING;
      return ended ? session.withMovedAt(Math.max(session.movedAt(), now)) : session;
    }

    private Session.@Nullable Command commandAfter(Session session, Session.@Nullable Halt halt) {
      if (window == Session.Window.State.UNREAD) {
        return session.command();
      }
      return running == null || halt != null ? null : running.command();
    }

    private static long hungSince(Running running, long later, long now) {
      long hangAt = Math.max(running.command().startedAt(), later) + running.hangAfter();
      return running.hangAfter() > 0 && now >= hangAt ? hangAt : 0;
    }

    private long quietOf(Session session, Session.@Nullable Halt halt, long later, long now) {
      return running != null && halt == null
          ? hungSince(running, later, now)
          : quietSince(session, halt, later, now);
    }

    private long quietSince(Session session, Session.@Nullable Halt halt, long later, long now) {
      long last = Math.max(later, halt == null ? 0 : halt.at());
      if (halt == null && session.halt() == null && printedAt > last) {
        last = printedAt;
      }
      boolean stale = halt == null || halt.kind() == Session.Halt.Kind.IDLE;
      return stale && last > 0 && now - last >= staleAfter ? last : 0;
    }

    private Session.Halt goneHalt(Session.@Nullable Halt standing, long now) {
      return standing != null && standing.kind() == Session.Halt.Kind.GONE
          ? standing
          : new Session.Halt(Session.Halt.Kind.GONE, now, exitTail);
    }

    private Session.@Nullable Window windowAfter(Session session, long now) {
      Session.Window held = session.window();
      if (window == Session.Window.State.UNREAD) {
        return held;
      }
      return held != null && held.state() == window && held.printedAt() == printedAt
          ? held
          : new Session.Window(window, now, printedAt);
    }

    /**
     * A command found running, and how long it may run with no sign before it is quiet; 0: never.
     */
    public record Running(Session.Command command, long hangAfter) {}
  }
}
