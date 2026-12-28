package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.Standing;
import dev.jagt.orchestrator.task.turn.StepBeat;
import dev.jagt.orchestrator.testing.FakeClock;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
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
        arguments(new ProgressStep.JudgeRound(), 1, 0),
        arguments(new ProgressStep.Deploy(), 1, 0));
  }

  @ParameterizedTest
  @MethodSource("budgets")
  void missedBeatSpendsTheRetriesAndRestartsOfItsStepsRow(
      ProgressStep step, int retries, int restarts) {
    StepPolicy row = StepPolicy.of(step, Budgets.uniform(Duration.ofMinutes(1)));

    assertThat(row)
        .extracting(StepPolicy::retries, StepPolicy::restarts)
        .containsExactly(retries, restarts);
  }

  static Stream<Arguments> stops() {
    return Stream.of(
        arguments(new ProgressStep.HostRead(), TaskStop.Trigger.CHECKS),
        arguments(new ProgressStep.InfraRerun(), TaskStop.Trigger.INFRA),
        arguments(new ProgressStep.Deploy(), TaskStop.Trigger.DEPLOY_UNREAD));
  }

  static Stream<Arguments> owed() {
    return Stream.of(
        arguments(TaskStop.Trigger.MISS),
        arguments(TaskStop.Trigger.ACCEPTANCE_FAILED),
        arguments(TaskStop.Trigger.ACCEPTANCE_UNREAD));
  }

  @ParameterizedTest
  @MethodSource("owed")
  void aStopFactIsWrittenByTheRowAsTheMissesAndAcceptanceStopsAre(TaskStop.Trigger trigger) {
    TaskStop owed = new TaskStop(trigger, 5L, "the fact's own words");
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.pending(new Standing.Pending(null, List.of(owed))))
            .build();
    Reconciler reconciler =
        new Reconciler(chart, Arbiter.Profile.OFF, Budgets.uniform(Duration.ofMinutes(1)));

    Decision decided = reconciler.decide(Stored.of(chart, task), 60_000L);

    assertThat(decided).isEqualTo(new Decision.Stop(new ProgressStep.JudgeRound(), owed));
  }

  @ParameterizedTest
  @MethodSource("stops")
  void anExhaustedStepStopsOnTheTriggerOfItsRow(ProgressStep step, TaskStop.Trigger trigger) {
    Optional<Decision> ending =
        StepPolicy.of(step, Budgets.uniform(Duration.ofMinutes(1))).ending(5L);

    assertThat(ending)
        .contains(new Decision.Stop(step, new TaskStop(trigger, 5L, trigger.reason())));
  }

  @Test
  void missedSessionBeatIsRetriedWithItsAttemptStoredBeforeTheDecisionReturns() {
    TaskState silent =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.beats(Map.of("SESSION_TURN", new StepBeat(0, 0, 0, 0, "1"))))
            .build();
    ReducingStore store = mock(ReducingStore.class);
    AtomicReference<TaskState> written = new AtomicReference<>();
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          written.set(
              write.apply(new TaskReducer(chart, _ -> {}, _ -> {}, _ -> {}, _ -> {}), silent));
          return true;
        });
    Reconciliations reconciliations =
        new Reconciliations(store, new FakeClock(Instant.ofEpochMilli(60_000)));

    Reconciliations.Reconciled reconciled =
        reconciliations.reconcile(
            "ABC-42", Budgets.uniform(Duration.ofMinutes(1)), Arbiter.Profile.OFF, () -> false);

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
            TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
                .standing(sb -> sb.beats(Map.of("SESSION_TURN", new StepBeat(0, 0, 0, 0, "1"))))
                .build());
    Clock clock = new FakeClock(Instant.ofEpochMilli(60_000));
    Budgets budgets = Budgets.uniform(Duration.ofMinutes(1));
    new Reconciliations(store, clock)
        .reconcile("ABC-42", budgets, Arbiter.Profile.OFF, () -> false);
    Reconciliations restarted = new Reconciliations(store, clock);

    Reconciliations.Reconciled reconciled =
        restarted.reconcile("ABC-42", budgets, Arbiter.Profile.OFF, () -> false);

    assertThat(reconciled.decision()).isEqualTo(new Decision.Stay());
  }

  @Test
  void requestUnreadPastItsChecksBudgetStopsOnChecksAndTheNextReadEndsIt() {
    FakeReducingStore store =
        new FakeReducingStore(
            chart,
            new TaskReducer(chart, _ -> {}, _ -> {}, _ -> {}, _ -> {})
                .hosts()
                .checksUnread(
                    TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
                        .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
                        .build()
                        .withChecks(c -> c.toBuilder().headTip("aaa").unresolvedThreads(0).build()),
                    new ChecksUnread(0, "list_pipelines: 403 Forbidden")));
    Reconciliations reconciliations =
        new Reconciliations(store, new FakeClock(Instant.ofEpochMilli(60_000)));
    Budgets budgets = Budgets.uniform(Duration.ofMinutes(1));

    Decision unread =
        reconciliations.reconcile("ABC-42", budgets, Arbiter.Profile.OFF, () -> false).decision();
    TaskReducer reducer = new TaskReducer(chart, _ -> {}, _ -> {}, _ -> {}, _ -> {});
    store.hold(
        reducer
            .hosts()
            .checksRead(
                reducer
                    .standing()
                    .stop(
                        store.held(),
                        new TaskStop(TaskStop.Trigger.CHECKS, 60_000, "checks cannot be read"),
                        60_000),
                dev.jagt.orchestrator.flow.deploy.Pipeline.RUNNING,
                new dev.jagt.orchestrator.port.codehost.PushedTips("aaa"),
                List.of()));
    reconciliations.reconcile("ABC-42", budgets, Arbiter.Profile.OFF, () -> false);

    assertThat(unread)
        .isEqualTo(
            new Decision.Stop(
                new ProgressStep.HostRead(),
                new TaskStop(TaskStop.Trigger.CHECKS, 60_000, "checks cannot be read")));
    assertThat(store.held().work().stop()).isNull();
  }
}
