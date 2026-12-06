package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Reconciler.Decision;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.StepBeat;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ReconcilerRetriesAndStopsTest {

  private final TaskChart chart = new TaskChart(Composition.builtIn());

  static Stream<Arguments> budgets() {
    return Stream.of(
        arguments(new ProgressStep.SessionTurn(), 1, 1),
        arguments(new ProgressStep.Verifying(), 1, 0),
        arguments(new ProgressStep.HostRead(), 0, 0),
        arguments(new ProgressStep.InfraRerun(), 2, 0),
        arguments(new ProgressStep.JudgeRound(), 0, 0),
        arguments(new ProgressStep.Deploy(), 0, 0));
  }

  @ParameterizedTest
  @MethodSource("budgets")
  void missedBeatSpendsTheRetriesAndRestartsOfItsStepsRow(
      ProgressStep step, int retries, int restarts) {
    StepPolicy row = StepPolicy.of(step, Reconciler.Budgets.uniform(Duration.ofMinutes(1)));

    assertThat(row)
        .extracting(StepPolicy::retries, StepPolicy::restarts)
        .containsExactly(retries, restarts);
  }

  static Stream<Arguments> stops() {
    return Stream.of(
        arguments(new ProgressStep.Verifying(), TaskStop.Trigger.UNCHANGED_FAILURE),
        arguments(new ProgressStep.HostRead(), TaskStop.Trigger.CHECKS),
        arguments(new ProgressStep.InfraRerun(), TaskStop.Trigger.INFRA),
        arguments(new ProgressStep.Deploy(), TaskStop.Trigger.DEPLOY_UNREAD));
  }

  @ParameterizedTest
  @MethodSource("stops")
  void anExhaustedStepStopsOnTheTriggerOfItsRow(ProgressStep step, TaskStop.Trigger trigger) {
    Optional<TaskStop> stop =
        StepPolicy.of(step, Reconciler.Budgets.uniform(Duration.ofMinutes(1))).stop(5L);

    assertThat(stop).contains(new TaskStop(trigger, 5L, trigger.reason()));
  }

  @Test
  void missedSessionBeatIsRetriedWithItsAttemptStoredBeforeTheDecisionReturns() {
    TaskState silent =
        TaskState.builder("proj", "/wt", TaskStatus.IN_PROGRESS)
            .beats(Map.of("SESSION_TURN", new StepBeat(0, 0, 0, 0, "1")))
            .build();
    ReducingStore store = mock(ReducingStore.class);
    AtomicReference<TaskState> written = new AtomicReference<>();
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          written.set(write.apply(new TaskReducer(chart, _ -> {}, _ -> {}), silent));
          return true;
        });
    FlowReports reports =
        new FlowReports(
            store,
            Clock.fixed(Instant.ofEpochMilli(60_000), ZoneOffset.UTC),
            new Checkers(chart),
            new FlowRules(chart));

    FlowReports.Reconciled reconciled =
        reports.reconcile(
            "ABC-42",
            Reconciler.Budgets.uniform(Duration.ofMinutes(1)),
            Arbiter.Profile.OFF,
            () -> false);

    assertThat(reconciled.decision()).isEqualTo(new Decision.Retry(new ProgressStep.SessionTurn()));
    assertThat(written.get().standing().beats())
        .extractingByKey("SESSION_TURN")
        .extracting(StepBeat::attempts)
        .isEqualTo(1);
  }

  @Test
  void retriedSessionBeatIsNotRetriedAgainWhenDecidedAfterRestart() {
    FakeReducingStore store =
        new FakeReducingStore(
            chart,
            TaskState.builder("proj", "/wt", TaskStatus.IN_PROGRESS)
                .beats(Map.of("SESSION_TURN", new StepBeat(0, 0, 0, 0, "1")))
                .build());
    Clock clock = Clock.fixed(Instant.ofEpochMilli(60_000), ZoneOffset.UTC);
    Reconciler.Budgets budgets = Reconciler.Budgets.uniform(Duration.ofMinutes(1));
    new FlowReports(store, clock, new Checkers(chart), new FlowRules(chart))
        .reconcile("ABC-42", budgets, Arbiter.Profile.OFF, () -> false);
    FlowReports restarted =
        new FlowReports(store, clock, new Checkers(chart), new FlowRules(chart));

    FlowReports.Reconciled reconciled =
        restarted.reconcile("ABC-42", budgets, Arbiter.Profile.OFF, () -> false);

    assertThat(reconciled.decision()).isEqualTo(new Decision.Stay());
  }

  @Test
  void requestUnreadPastItsChecksBudgetStopsOnChecksAndTheNextReadEndsIt() {
    FakeReducingStore store =
        new FakeReducingStore(
            chart,
            new TaskReducer(chart, _ -> {}, _ -> {})
                .checksUnread(
                    TaskState.builder("proj", "/wt", TaskStatus.CI_POLLING)
                        .mrUrl("http://mr/1")
                        .headTip("aaa")
                        .unresolvedThreads(0)
                        .build(),
                    new ChecksUnread(0, "list_pipelines: 403 Forbidden")));
    FlowReports reports =
        new FlowReports(
            store,
            Clock.fixed(Instant.ofEpochMilli(60_000), ZoneOffset.UTC),
            new Checkers(chart),
            new FlowRules(chart));
    Reconciler.Budgets budgets = Reconciler.Budgets.uniform(Duration.ofMinutes(1));

    Decision unread =
        reports.reconcile("ABC-42", budgets, Arbiter.Profile.OFF, () -> false).decision();
    TaskReducer reducer = new TaskReducer(chart, _ -> {}, _ -> {});
    store.hold(
        reducer.checksRead(
            reducer.stop(
                store.held(),
                new TaskStop(TaskStop.Trigger.CHECKS, 60_000, "checks cannot be read"),
                60_000),
            "running",
            "aaa"));
    reports.reconcile("ABC-42", budgets, Arbiter.Profile.OFF, () -> false);

    assertThat(unread)
        .isEqualTo(
            new Decision.Stop(
                new ProgressStep.HostRead(),
                new TaskStop(TaskStop.Trigger.CHECKS, 60_000, "checks cannot be read")));
    assertThat(store.held().work().stop()).isNull();
  }
}
