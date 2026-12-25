package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.task.session.Session;
import java.util.List;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import org.jspecify.annotations.Nullable;

final class SessionSignsArbitraries {

  private SessionSignsArbitraries() {}

  static Arbitrary<List<SessionSign>> sequences() {
    return Arbitraries.<SessionSign>of(
            new SessionSign.WorkStarted(),
            new SessionSign.Called(),
            new SessionSign.ToolUsed(),
            new SessionSign.TurnEnded(null),
            new SessionSign.TurnFailed("overloaded"),
            new SessionSign.Ended("exit"),
            new SessionSign.Restarted("clear"),
            read(Session.Window.State.RUNNING, 500, null),
            read(Session.Window.State.RUNNING, 3_600_000, null),
            read(Session.Window.State.DEAD_SHELL, 500, "exit"),
            read(Session.Window.State.MISSING, 500, null),
            read(Session.Window.State.UNREAD, 500, null))
        .list()
        .ofMinSize(1)
        .ofMaxSize(8);
  }

  static Arbitrary<List<List<SessionSign>>> tieGroups() {
    return Arbitraries.<SessionSign>of(
            new SessionSign.WorkStarted(),
            new SessionSign.Called(),
            new SessionSign.ToolUsed(),
            new SessionSign.TurnEnded(null),
            new SessionSign.TurnFailed("overloaded"),
            new SessionSign.Ended("exit"),
            new SessionSign.Restarted("clear"))
        .list()
        .ofMinSize(1)
        .ofMaxSize(5)
        .list()
        .ofMinSize(1)
        .ofMaxSize(5);
  }

  private static SessionSign read(
      Session.Window.State window, long staleAfter, @Nullable String exitTail) {
    return new SessionSign.Read(window, 0, 0, 0, staleAfter, exitTail, null);
  }
}
