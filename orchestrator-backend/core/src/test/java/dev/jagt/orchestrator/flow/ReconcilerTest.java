package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Reconciler.Decision;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.StepBeat;
import dev.jagt.orchestrator.task.turn.Turn;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ReconcilerTest {

  private final TaskChart chart = new TaskChart(Composition.builtIn());
  private final Reconciler reconciler =
      new Reconciler(
          chart,
          new Arbiter.Profile(MasterMode.ACT, Set.of("plan", "deploy")),
          Reconciler.Budgets.uniform(Duration.ofMinutes(1)));

  static Stream<Arguments> decisions() {
    ProgressStep turn = new ProgressStep.SessionTurn();
    ProgressStep read = new ProgressStep.HostRead();
    ProgressStep deploy = new ProgressStep.Deploy();
    ProgressStep round = new ProgressStep.JudgeRound();
    return Stream.of(
        arguments(
            "a closed task has nothing in flight",
            Map.of("lifecycle", "DONE"),
            Pipeline.UNKNOWN,
            Map.of(),
            60_000L,
            new Decision.Stay()),
        arguments(
            "a fresh session beat waits",
            Map.of("lifecycle", "IN_PROGRESS"),
            Pipeline.UNKNOWN,
            Map.of(turn, new Beat(turn, 0, 0, 0, 0)),
            59_999L,
            new Decision.Stay()),
        arguments(
            "a missed session beat nudges first",
            Map.of("lifecycle", "IN_PROGRESS"),
            Pipeline.UNKNOWN,
            Map.of(turn, new Beat(turn, 0, 0, 0, 0)),
            60_000L,
            new Decision.Retry(turn)),
        arguments(
            "a missed session beat past its nudge relays",
            Map.of("lifecycle", "IN_PROGRESS"),
            Pipeline.UNKNOWN,
            Map.of(turn, new Beat(turn, 0, 0, 1, 0)),
            60_000L,
            new Decision.Restart(turn)),
        arguments(
            "a missed session beat past its relay stops silent",
            Map.of("lifecycle", "IN_PROGRESS"),
            Pipeline.UNKNOWN,
            Map.of(turn, new Beat(turn, 0, 0, 2, 0)),
            60_000L,
            new Decision.Stop(
                turn, new TaskStop(TaskStop.Trigger.SILENT, 60_000L, "session silent"))),
        arguments(
            "a session beat waits while a checker reads",
            Map.of("lifecycle", "IN_PROGRESS", "acceptance", "READING"),
            Pipeline.UNKNOWN,
            Map.of(turn, new Beat(turn, 0, 0, 0, 0)),
            60_000L,
            new Decision.Stay()),
        arguments(
            "red checks on a failed request land nothing new",
            Map.of("lifecycle", "CI_FAILED", "request", "OPEN", "checks", "READ"),
            Pipeline.RED,
            Map.of(read, new Beat(read, 0, 0, 0, 0)),
            0L,
            new Decision.Stay()),
        arguments(
            "a task stopped on a host read keeps no session beat",
            Map.of("lifecycle", "IN_PROGRESS", "stop", "HOST_READ"),
            Pipeline.UNKNOWN,
            Map.of(turn, new Beat(turn, 0, 0, 0, 0)),
            60_000L,
            new Decision.Stay()),
        arguments(
            "green checks on the head of a polled request land reviewed",
            Map.of("lifecycle", "CI_POLLING", "request", "OPEN", "checks", "READ"),
            Pipeline.GREEN,
            Map.of(read, new Beat(read, 0, 0, 0, 0)),
            0L,
            new Decision.Land(read, new TaskMove.Ticked(true, false, true, false, false, false))),
        arguments(
            "red checks on the head of a polled request land failed",
            Map.of("lifecycle", "CI_POLLING", "request", "OPEN", "checks", "READ"),
            Pipeline.RED,
            Map.of(read, new Beat(read, 0, 0, 0, 0)),
            0L,
            new Decision.Land(read, new TaskMove.Ticked(false, true, true, false, false, false))),
        arguments(
            "a polled request read on another head lands nothing",
            Map.of("lifecycle", "CI_POLLING", "request", "OPEN", "checks", "STALE"),
            Pipeline.GREEN,
            Map.of(read, new Beat(read, 0, 0, 0, 0)),
            0L,
            new Decision.Stay()),
        arguments(
            "the judge round the master holds waits on a missed beat",
            Map.of("lifecycle", "PLAN_PENDING"),
            Pipeline.UNKNOWN,
            Map.of(round, new Beat(round, 0, 0, 1, 0)),
            60_000L,
            new Decision.Stay()),
        arguments(
            "a second red deploy read lands the conflict",
            Map.of("lifecycle", "DEPLOYED", "deploy", "LANDING"),
            Pipeline.RED,
            Map.of(deploy, new Beat(deploy, 0, 0, 0, 1)),
            0L,
            new Decision.Land(deploy, new TaskMove.Ticked(false, false, true, true, false, false))),
        arguments(
            "a first red deploy read re-runs its failed jobs",
            Map.of("lifecycle", "DEPLOYED", "deploy", "LANDING"),
            Pipeline.RED,
            Map.of(deploy, new Beat(deploy, 0, 0, 0, 0)),
            0L,
            new Decision.Rerun(deploy)),
        arguments(
            "a green deploy read leaves nothing in flight",
            Map.of("lifecycle", "DEPLOYED", "deploy", "LANDING"),
            Pipeline.GREEN,
            Map.of(deploy, new Beat(deploy, 0, 0, 1, 0)),
            60_000L,
            new Decision.Stay()));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("decisions")
  void decidesWhatTheStoredFactsCallFor(
      String fact,
      Map<String, String> regions,
      Pipeline pipeline,
      Map<ProgressStep, Beat> beats,
      long now,
      Decision expected) {
    Map<String, String> plain = new HashMap<>(chart.chart().initial().toPlain());
    plain.putAll(regions);
    Reconciler.Stored task =
        new Reconciler.Stored(chart.chart().configuration(plain), pipeline, pipeline, beats, true);

    Decision decided = reconciler.decide(task, now);

    assertThat(decided).isEqualTo(expected);
  }

  @Test
  void theHostHoldsApprovedRequestWhileItsChecksRunWhereTheMasterDeploys() {
    Map<String, String> plain = new HashMap<>(chart.chart().initial().toPlain());
    plain.putAll(Map.of("lifecycle", "APPROVED", "request", "OPEN", "checks", "READ"));
    Reconciler.Stored task =
        new Reconciler.Stored(
            chart.chart().configuration(plain), Pipeline.RUNNING, Pipeline.UNKNOWN, Map.of(), true);

    assertThat(reconciler.holder(task)).isEqualTo(Turn.Holder.CI);
  }

  @Test
  void theHostHoldsApprovedRequestWhoseLastReadOfItsChecksFailedEvenWhereTheStoredReadIsGreen() {
    Map<String, String> plain = new HashMap<>(chart.chart().initial().toPlain());
    plain.putAll(Map.of("lifecycle", "APPROVED", "request", "OPEN", "checks", "UNREAD"));
    Reconciler.Stored task =
        new Reconciler.Stored(
            chart.chart().configuration(plain), Pipeline.GREEN, Pipeline.UNKNOWN, Map.of(), true);

    assertThat(reconciler.holder(task)).isEqualTo(Turn.Holder.CI);
  }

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
          written.set(write.apply(new TaskReducer(chart, stale -> {}, gap -> {}), silent));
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
            new TaskReducer(chart, stale -> {}, gap -> {})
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
    TaskReducer reducer = new TaskReducer(chart, stale -> {}, gap -> {});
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

  @Test
  void lostReachOfJagtsOwnHoldsTheHostReadClockUntilItReturns() {
    FakeReducingStore store =
        new FakeReducingStore(
            chart,
            TaskState.builder("proj", "/wt", TaskStatus.CI_POLLING)
                .mrUrl("http://mr/1")
                .beats(Map.of("HOST_READ", new StepBeat(0, 0, 0, 0, "http://mr/1")))
                .build());
    Reconciler.Budgets budgets = Reconciler.Budgets.uniform(Duration.ofMinutes(1));
    new FlowReports(
            store,
            Clock.fixed(Instant.ofEpochMilli(60_000), ZoneOffset.UTC),
            new Checkers(chart),
            new FlowRules(chart))
        .reconcile("ABC-42", budgets.withReachLost(true), Arbiter.Profile.OFF, () -> false);
    FlowReports reached =
        new FlowReports(
            store,
            Clock.fixed(Instant.ofEpochMilli(119_000), ZoneOffset.UTC),
            new Checkers(chart),
            new FlowRules(chart));

    Decision decided =
        reached.reconcile("ABC-42", budgets, Arbiter.Profile.OFF, () -> false).decision();

    assertThat(decided).isEqualTo(new Decision.Stay());
  }

  static Stream<Arguments> storedIds() {
    return Stream.of(
        arguments(new ProgressStep.SessionTurn(), "SESSION_TURN"),
        arguments(new ProgressStep.Verifying(), "VERIFICATION"),
        arguments(new ProgressStep.HostRead(), "HOST_READ"),
        arguments(new ProgressStep.InfraRerun(), "INFRA_RERUN"),
        arguments(new ProgressStep.JudgeRound(), "JUDGE_ROUND"),
        arguments(new ProgressStep.Deploy(), "DEPLOY"));
  }

  @ParameterizedTest
  @MethodSource("storedIds")
  void storedBeatIsReadForTheStepItsIdNames(ProgressStep step, String id) {
    TaskState task =
        TaskState.builder("proj", "/wt", TaskStatus.IN_PROGRESS)
            .beats(Map.of(id, new StepBeat(1, 2, 3, 4, "5")))
            .build();

    Reconciler.Stored stored = Reconciler.Stored.of(chart, task);

    assertThat(stored.beats()).containsExactly(Map.entry(step, new Beat(step, 1, 2, 3, 4)));
  }

  @Test
  void deployReadsRedWhileRedPipelinesHoldIt() {
    TaskState task =
        TaskState.builder("proj", "/wt", TaskStatus.DEPLOYED)
            .deployment(
                Deployment.defaults()
                    .withTargets(
                        List.of(
                            Deployment.Target.of("api", "dev")
                                .withConflict(Conflict.of(Deployment.Cause.RED_PIPELINE, 0)))))
            .build();

    Reconciler.Stored stored = Reconciler.Stored.of(chart, task);

    assertThat(stored.deploy()).isEqualTo(Pipeline.RED);
  }

  @Test
  void deployReadsUnknownWhileNoConflictHoldsIt() {
    TaskState task =
        TaskState.builder("proj", "/wt", TaskStatus.DEPLOYED)
            .deployment(
                Deployment.defaults().withTargets(List.of(Deployment.Target.of("api", "dev"))))
            .build();

    Reconciler.Stored stored = Reconciler.Stored.of(chart, task);

    assertThat(stored.deploy()).isEqualTo(Pipeline.UNKNOWN);
  }
}
