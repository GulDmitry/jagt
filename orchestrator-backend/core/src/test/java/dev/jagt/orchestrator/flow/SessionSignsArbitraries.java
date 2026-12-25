package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.session.SessionSign;
import java.util.ArrayList;
import java.util.List;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;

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
            new SessionSign.Restarted(null))
        .list()
        .ofMinSize(1)
        .ofMaxSize(8);
  }

  static Arbitrary<List<List<SessionSign>>> tieGroups() {
    Arbitrary<List<SessionSign>> leader =
        Arbitraries.<SessionSign>of(
                new SessionSign.WorkStarted(),
                new SessionSign.TurnEnded(null),
                new SessionSign.TurnFailed("overloaded"),
                new SessionSign.Ended("exit"),
                new SessionSign.Restarted(null))
            .list()
            .ofMaxSize(1);
    Arbitrary<List<SessionSign>> alive =
        Arbitraries.<SessionSign>of(new SessionSign.Called(), new SessionSign.ToolUsed())
            .list()
            .ofMaxSize(3);
    return Combinators.combine(leader, alive)
        .as((first, rest) -> {
          List<SessionSign> group = new ArrayList<>(first);
          group.addAll(rest);
          return group;
        })
        .filter(group -> !group.isEmpty())
        .list()
        .ofMinSize(1)
        .ofMaxSize(5);
  }
}
