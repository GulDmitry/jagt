package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.Turn;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class FlowReportsTickTest {

  private final TaskReducer reducer =
      new TaskReducer(new TaskChart(Composition.builtIn()), stale -> {}, gap -> {});

  private final ReducingStore store = mock(ReducingStore.class);

  @ParameterizedTest(name = "{0}")
  @MethodSource("sessionsAfterTheRelay")
  void landsTheGreenHeadOnlyOnceTheSessionEndedTheRelayedTurn(
      String sessionCase,
      Session session,
      long now,
      Optional<TaskStatus> landsOn,
      boolean turnStaysOpen) {
    TaskState relayed =
        TaskState.builder("proj", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withMrUrl("http://mr/1", 1_000)
            .withHead("aaa")
            .withChecksRead("success", "aaa")
            .withTurn(Turn.none().relayed("answer", "retry the failed job", "", 1_000_000))
            .withSession(session);
    AtomicReference<TaskState> written = new AtomicReference<>();
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          written.set(write.apply(reducer, relayed));
          return true;
        });
    FlowReports reports =
        new FlowReports(
            store,
            Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC),
            new Checkers(new TaskChart(Composition.builtIn())),
            new FlowRules(new TaskChart(Composition.builtIn())));

    Optional<FlowReports.Landed> landed = reports.tick("ABC-42", Duration.ofMinutes(5));

    assertThat(landed.map(FlowReports.Landed::now)).isEqualTo(landsOn);
    assertThat(written.get().work().turnOrNone().open()).isEqualTo(turnStaysOpen);
  }

  static Stream<Arguments> sessionsAfterTheRelay() {
    return Stream.of(
        Arguments.of(
            "retried, then idle: lands",
            Session.defaults()
                .withMovedAt(1_001_000)
                .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 1_002_000, null)),
            1_003_000L,
            Optional.of(TaskStatus.REVIEWED),
            false),
        Arguments.of(
            "retried, then quiet: lands",
            Session.defaults().withMovedAt(1_001_000).withQuietSince(1_001_000),
            1_003_000L,
            Optional.of(TaskStatus.REVIEWED),
            false),
        Arguments.of(
            "idle since before the relay, within the grace: stays",
            Session.defaults()
                .withMovedAt(500_000)
                .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 900_000, null)),
            1_060_000L,
            Optional.empty(),
            true),
        Arguments.of(
            "idle at the relay's own instant, within the grace: stays",
            Session.defaults()
                .withMovedAt(900_000)
                .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 1_000_000, null)),
            1_060_000L,
            Optional.empty(),
            true),
        Arguments.of(
            "quiet since the relay's own instant, within the grace: stays",
            Session.defaults().withMovedAt(900_000).withQuietSince(1_000_000),
            1_060_000L,
            Optional.empty(),
            true),
        Arguments.of(
            "never started, within the grace: stays",
            Session.defaults(),
            1_060_000L,
            Optional.empty(),
            true),
        Arguments.of(
            "never started, the grace just spent: lands",
            Session.defaults(),
            1_300_000L,
            Optional.of(TaskStatus.REVIEWED),
            false),
        Arguments.of(
            "idle, last signed at the relay's own instant, past the grace: lands",
            Session.defaults()
                .withMovedAt(1_000_000)
                .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 900_000, null)),
            1_300_000L,
            Optional.of(TaskStatus.REVIEWED),
            false),
        Arguments.of(
            "working since the relay, past the grace: stays",
            Session.defaults().withMovedAt(1_299_000),
            1_300_000L,
            Optional.empty(),
            true));
  }
}
