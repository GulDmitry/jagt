package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class FlowReportsTickTest {

  private final TaskReducer reducer =
      new TaskReducer(new TaskChart(Composition.builtIn()), stale -> {}, gap -> {});

  private final ReducingStore store = mock(ReducingStore.class);

  private final FlowReports reports =
      new FlowReports(
          store,
          Clock.fixed(Instant.ofEpochMilli(5_000_000), ZoneOffset.UTC),
          new Checkers(new TaskChart(Composition.builtIn())),
          new FlowRules(new TaskChart(Composition.builtIn())));

  @ParameterizedTest(name = "{0} approved={1} lands {2}")
  @MethodSource("greenSilences")
  void landsWhereChecksApprovalAndThreadsSay(
      TaskStatus standing, boolean approved, TaskStatus landsOn, String line) {
    TaskState green =
        TaskState.builder("proj", "/wt", standing)
            .mrUrl("http://mr/1")
            .pipelineStatus("success")
            .checksTip("aaa")
            .headTip("aaa")
            .unresolvedThreads(0)
            .approved(approved)
            .build();
    AtomicReference<TaskState> written = new AtomicReference<>();
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          written.set(write.apply(reducer, green));
          return true;
        });

    Optional<FlowReports.Landed> landed = reports.tick("ABC-42", Duration.ofMinutes(5));

    assertThat(landed).contains(new FlowReports.Landed(standing, landsOn));
    assertThat(written.get().standing().message()).isEqualTo(line);
  }

  static Stream<Arguments> greenSilences() {
    return Stream.of(
        Arguments.of(
            TaskStatus.CI_POLLING,
            false,
            TaskStatus.REVIEWED,
            "reviewed — checks green, no unresolved comments"),
        Arguments.of(
            TaskStatus.CI_FAILED,
            false,
            TaskStatus.REVIEWED,
            "reviewed — checks green, no unresolved comments"),
        Arguments.of(
            TaskStatus.IN_PROGRESS,
            false,
            TaskStatus.REVIEWED,
            "reviewed — checks green, no unresolved comments"),
        Arguments.of(
            TaskStatus.CI_POLLING,
            true,
            TaskStatus.APPROVED,
            "approved — checks green, request approved"),
        Arguments.of(
            TaskStatus.CI_FAILED,
            true,
            TaskStatus.APPROVED,
            "approved — checks green, request approved"),
        Arguments.of(
            TaskStatus.IN_PROGRESS,
            true,
            TaskStatus.APPROVED,
            "approved — checks green, request approved"),
        Arguments.of(
            TaskStatus.REVIEWED,
            true,
            TaskStatus.APPROVED,
            "approved — checks green, request approved"),
        Arguments.of(
            TaskStatus.APPROVED,
            false,
            TaskStatus.REVIEWED,
            "reviewed — checks green, no unresolved comments"));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("factsThatHold")
  void landsNothingAndWritesNothingWhereOneFactHoldsOrNoEdgeLeaves(
      String holding, TaskStatus standing, UnaryOperator<TaskState> fact) {
    TaskState held =
        fact.apply(
            TaskState.builder("proj", "/wt", standing)
                .mrUrl("http://mr/1")
                .pipelineStatus("success")
                .checksTip("aaa")
                .headTip("aaa")
                .unresolvedThreads(0)
                .build());
    AtomicReference<TaskState> written = new AtomicReference<>();
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          written.set(write.apply(reducer, held));
          return true;
        });

    Optional<FlowReports.Landed> landed = reports.tick("ABC-42", Duration.ofMinutes(5));

    assertThat(landed).isEmpty();
    assertThat(written.get()).isSameAs(held);
  }

  static Stream<Arguments> factsThatHold() {
    return Stream.of(
        Arguments.of(
            "a thread unresolved",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>) task -> task.withUnresolvedThreads(2)),
        Arguments.of(
            "threads never read",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>) task -> task.toBuilder().unresolvedThreads(null).build()),
        Arguments.of(
            "checks on another tip",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>) task -> task.withHead("bbb")),
        Arguments.of(
            "checks unread",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>)
                task -> task.toBuilder().pipelineStatus(null).checksTip(null).build()),
        Arguments.of(
            "checks red",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>) task -> task.withChecksRead("failed", "aaa")),
        Arguments.of(
            "no request",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>) task -> task.toBuilder().mrUrl(null).build()),
        Arguments.of(
            "request merged",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>) task -> task.withMerged("proj", true)),
        Arguments.of(
            "a stop",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>)
                task -> task.withStop(new TaskStop(TaskStop.Trigger.ROUNDS, 2, "rounds running"))),
        Arguments.of(
            "a question",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>) task -> task.withReport(AgentReport.QUESTION)),
        Arguments.of(
            "the session working",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>)
                task -> task.withSession(Session.defaults().withMovedAt(4_999_000))),
        Arguments.of("stands SHIPPING", TaskStatus.SHIPPING, UnaryOperator.<TaskState>identity()),
        Arguments.of(
            "stands REVIEW_PENDING",
            TaskStatus.REVIEW_PENDING,
            UnaryOperator.<TaskState>identity()),
        Arguments.of("stands VERIFYING", TaskStatus.VERIFYING, UnaryOperator.<TaskState>identity()),
        Arguments.of(
            "stands PLAN_PENDING", TaskStatus.PLAN_PENDING, UnaryOperator.<TaskState>identity()),
        Arguments.of("stands NEW", TaskStatus.NEW, UnaryOperator.<TaskState>identity()),
        Arguments.of("stands DEPLOYED", TaskStatus.DEPLOYED, UnaryOperator.<TaskState>identity()),
        Arguments.of(
            "stands DEPLOY_CONFLICT",
            TaskStatus.DEPLOY_CONFLICT,
            UnaryOperator.<TaskState>identity()),
        Arguments.of("stands REVERTED", TaskStatus.REVERTED, UnaryOperator.<TaskState>identity()),
        Arguments.of("stands DONE", TaskStatus.DONE, UnaryOperator.<TaskState>identity()));
  }

  @Test
  void secondTickLandsNothing() {
    AtomicReference<TaskState> stored =
        new AtomicReference<>(
            TaskState.builder("proj", "/wt", TaskStatus.CI_POLLING)
                .mrUrl("http://mr/1")
                .pipelineStatus("success")
                .checksTip("aaa")
                .headTip("aaa")
                .unresolvedThreads(0)
                .build());
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          stored.set(write.apply(reducer, stored.get()));
          return true;
        });
    reports.tick("ABC-42", Duration.ofMinutes(5));

    Optional<FlowReports.Landed> second = reports.tick("ABC-42", Duration.ofMinutes(5));

    assertThat(second).isEmpty();
  }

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
            .withUnresolvedThreads(0)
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
