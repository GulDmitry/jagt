package dev.jagt.orchestrator.flow.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.jagt.orchestrator.task.session.Session;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class SessionSignTieTest {

  static Stream<Arguments> ties() {
    Session turnEnded =
        Session.defaults()
            .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 2_000, null))
            .withMovedAt(2_000);
    Session failed =
        Session.defaults()
            .withHalt(new Session.Halt(Session.Halt.Kind.FAILED, 2_000, "overloaded"))
            .withMovedAt(2_000);
    Session gone =
        Session.defaults()
            .withHalt(new Session.Halt(Session.Halt.Kind.GONE, 2_000, "exit"))
            .withMovedAt(2_000);
    Session restarted =
        Session.defaults()
            .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 2_000, "clear"))
            .withMovedAt(2_000);
    Session earlier =
        Session.defaults()
            .withHalt(new Session.Halt(Session.Halt.Kind.GONE, 1_000, "exit"))
            .withMovedAt(1_000);
    Session started = Session.defaults().withWorkStartedAt(2_000).withMovedAt(2_000);
    return Stream.of(
        arguments(
            turnEnded,
            new SessionSign.TurnFailed("overloaded"),
            new Session.Halt(Session.Halt.Kind.FAILED, 2_000, "overloaded")),
        arguments(
            failed,
            new SessionSign.Ended("exit"),
            new Session.Halt(Session.Halt.Kind.GONE, 2_000, "exit")),
        arguments(
            gone,
            new SessionSign.Restarted("clear"),
            new Session.Halt(Session.Halt.Kind.IDLE, 2_000, "clear")),
        arguments(
            restarted,
            new SessionSign.Ended("exit"),
            new Session.Halt(Session.Halt.Kind.IDLE, 2_000, "clear")),
        arguments(
            gone,
            new SessionSign.TurnFailed("overloaded"),
            new Session.Halt(Session.Halt.Kind.GONE, 2_000, "exit")),
        arguments(
            failed,
            new SessionSign.TurnEnded(null),
            new Session.Halt(Session.Halt.Kind.FAILED, 2_000, "overloaded")),
        arguments(
            restarted,
            new SessionSign.Restarted("compact"),
            new Session.Halt(Session.Halt.Kind.IDLE, 2_000, "compact")),
        arguments(
            failed,
            new SessionSign.TurnFailed("rate limit"),
            new Session.Halt(Session.Halt.Kind.FAILED, 2_000, "rate limit")),
        arguments(
            earlier,
            new SessionSign.TurnEnded(null),
            new Session.Halt(Session.Halt.Kind.IDLE, 2_000, null)),
        arguments(started, new SessionSign.TurnFailed("overloaded"), null),
        arguments(started, new SessionSign.TurnEnded(null), null),
        arguments(
            started,
            new SessionSign.Ended("exit"),
            new Session.Halt(Session.Halt.Kind.GONE, 2_000, "exit")),
        arguments(
            started,
            new SessionSign.Restarted("clear"),
            new Session.Halt(Session.Halt.Kind.IDLE, 2_000, "clear")));
  }

  @ParameterizedTest
  @MethodSource("ties")
  @Tag("scenario:session-host/a-tie-goes-to-the-higher-ranking-sign")
  void haltStandsOrYieldsByRankWhenStampedAtTheInstantOfWhatStands(
      Session standing, SessionSign sign, Session.@Nullable Halt expected) {
    Session after = sign.applyTo(standing, 2_000);

    assertThat(after.halt()).isEqualTo(expected);
  }
}
