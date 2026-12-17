package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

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

  @ParameterizedTest(name = "approved={0}")
  @ValueSource(booleans = {true, false})
  void keepsInProgressWhileTheWorktreeHoldsUnshippedWorkBehindGreenChecks(boolean approved) {
    TaskState green =
        TaskState.builder("proj", "/wt", TaskStatus.IN_PROGRESS)
            .mrUrl("http://mr/1")
            .pipelineStatus("success")
            .checksTip("aaa")
            .headTip("aaa")
            .unresolvedThreads(0)
            .approved(approved)
            .build();
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          return write.apply(reducer, green) != null;
        });

    Optional<FlowReports.Landed> landed =
        reports
            .reconcile(
                "ABC-42",
                Reconciler.Budgets.uniform(Duration.ofMinutes(5)),
                Arbiter.Profile.OFF,
                () -> true)
            .landed();

    assertThat(landed).isEmpty();
  }

  @Test
  void asksNoWorktreeWhenTheLandingIsNotOnTheRequestsStatus() {
    TaskState red =
        TaskState.builder("proj", "/wt", TaskStatus.CI_POLLING)
            .mrUrl("http://mr/1")
            .pipelineStatus("failed")
            .checksTip("aaa")
            .headTip("aaa")
            .build();
    BooleanSupplier unshipped = mock(BooleanSupplier.class);
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          return write.apply(reducer, red) != null;
        });

    reports
        .reconcile(
            "ABC-42",
            Reconciler.Budgets.uniform(Duration.ofMinutes(5)),
            Arbiter.Profile.OFF,
            unshipped)
        .landed();

    verifyNoInteractions(unshipped);
  }

  @ParameterizedTest(name = "{0} {1} approved={2} lands {3}")
  @MethodSource("greenSilences")
  void landsWhereChecksApprovalAndThreadsSay(
      TaskStatus standing, String checks, boolean approved, TaskStatus landsOn, String line) {
    TaskState green =
        TaskState.builder("proj", "/wt", standing)
            .mrUrl("http://mr/1")
            .pipelineStatus(checks)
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

    Optional<FlowReports.Landed> landed =
        reports
            .reconcile(
                "ABC-42",
                Reconciler.Budgets.uniform(Duration.ofMinutes(5)),
                Arbiter.Profile.OFF,
                () -> false)
            .landed();

    assertThat(landed).contains(new FlowReports.Landed(standing, landsOn));
    assertThat(written.get().standing().message()).isEqualTo(line);
  }

  static Stream<Arguments> greenSilences() {
    return Stream.of(
        Arguments.of(
            TaskStatus.CI_POLLING,
            "success",
            false,
            TaskStatus.REVIEWED,
            "reviewed — checks green, no unresolved comments"),
        Arguments.of(
            TaskStatus.CI_FAILED,
            "success",
            false,
            TaskStatus.REVIEWED,
            "reviewed — checks green, no unresolved comments"),
        Arguments.of(
            TaskStatus.IN_PROGRESS,
            "success",
            false,
            TaskStatus.REVIEWED,
            "reviewed — checks green, no unresolved comments"),
        Arguments.of(
            TaskStatus.CI_POLLING,
            "success",
            true,
            TaskStatus.APPROVED,
            "approved — checks green, request approved"),
        Arguments.of(
            TaskStatus.CI_FAILED,
            "success",
            true,
            TaskStatus.APPROVED,
            "approved — checks green, request approved"),
        Arguments.of(
            TaskStatus.IN_PROGRESS,
            "success",
            true,
            TaskStatus.APPROVED,
            "approved — checks green, request approved"),
        Arguments.of(
            TaskStatus.REVIEWED,
            "success",
            true,
            TaskStatus.APPROVED,
            "approved — checks green, request approved"),
        Arguments.of(
            TaskStatus.APPROVED,
            "success",
            false,
            TaskStatus.REVIEWED,
            "reviewed — checks green, no unresolved comments"),
        Arguments.of(
            TaskStatus.CI_POLLING,
            "failed",
            false,
            TaskStatus.CI_FAILED,
            "checks failed on the pushed head"),
        Arguments.of(
            TaskStatus.REVIEWED,
            "failed",
            false,
            TaskStatus.CI_FAILED,
            "checks failed on the pushed head"),
        Arguments.of(
            TaskStatus.APPROVED,
            "failed",
            true,
            TaskStatus.CI_FAILED,
            "checks failed on the pushed head"));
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

    Optional<FlowReports.Landed> landed =
        reports
            .reconcile(
                "ABC-42",
                Reconciler.Budgets.uniform(Duration.ofMinutes(5)),
                Arbiter.Profile.OFF,
                () -> false)
            .landed();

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
            "checks red at IN_PROGRESS",
            TaskStatus.IN_PROGRESS,
            (UnaryOperator<TaskState>) task -> task.withChecksRead("failed", "aaa")),
        Arguments.of(
            "checks red on a rerun armed",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>)
                task ->
                    task.withChecksRead("failed", "aaa")
                        .withInfraRetries(
                            List.of(InfraRetry.armed(0, "proj", "u", "j", "r", 1, 2)))),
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

  @ParameterizedTest(name = "{0} at {1} said {2}")
  @MethodSource("reportsAgainstTheFacts")
  void landsWhereTheFactsSayWhateverTheSessionReported(
      TaskStatus standing, String checks, TaskStatus said, TaskStatus landsOn) {
    AtomicReference<TaskState> stored =
        new AtomicReference<>(
            TaskState.builder("proj", "/wt", standing)
                .build()
                .withMrUrl("http://mr/1", 1_000)
                .withHead("aaa")
                .withChecksRead(checks, "aaa")
                .withUnresolvedThreads(0));
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          stored.set(write.apply(reducer, stored.get()));
          return true;
        });
    reports.report("ABC-42", said, "said so");

    reports
        .reconcile(
            "ABC-42",
            Reconciler.Budgets.uniform(Duration.ofMinutes(5)),
            Arbiter.Profile.OFF,
            () -> false)
        .landed();

    assertThat(stored.get().standing().status()).isEqualTo(landsOn);
  }

  static Stream<Arguments> reportsAgainstTheFacts() {
    return Stream.of(
        Arguments.of(TaskStatus.CI_FAILED, "failed", TaskStatus.CI_POLLING, TaskStatus.CI_FAILED),
        Arguments.of(TaskStatus.CI_POLLING, "success", TaskStatus.CI_FAILED, TaskStatus.REVIEWED),
        Arguments.of(TaskStatus.CI_POLLING, "success", TaskStatus.IN_PROGRESS, TaskStatus.REVIEWED),
        Arguments.of(TaskStatus.CI_POLLING, "success", TaskStatus.CI_POLLING, TaskStatus.REVIEWED));
  }

  @ParameterizedTest(name = "{0} stop, checks {1}")
  @MethodSource("hostReadStops")
  void endsHostReadStopOnlyOnChecksListedAndNotRed(
      TaskStop.Trigger trigger,
      String checks,
      Optional<FlowReports.Landed> landsOn,
      boolean stopEnds) {
    TaskState stopped =
        TaskState.builder("proj", "/wt", TaskStatus.CI_POLLING)
            .mrUrl("http://mr/1")
            .pipelineStatus(checks)
            .checksTip("aaa")
            .headTip("aaa")
            .unresolvedThreads(0)
            .build()
            .withStop(new TaskStop(trigger, 2, trigger.reason()));
    AtomicReference<TaskState> written = new AtomicReference<>();
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          written.set(write.apply(reducer, stopped));
          return true;
        });

    Optional<FlowReports.Landed> landed =
        reports
            .reconcile(
                "ABC-42",
                Reconciler.Budgets.uniform(Duration.ofMinutes(5)),
                Arbiter.Profile.OFF,
                () -> false)
            .landed();

    assertThat(landed).isEqualTo(landsOn);
    assertThat(written.get().work().stop() == null).isEqualTo(stopEnds);
  }

  static Stream<Arguments> hostReadStops() {
    return Stream.of(
        Arguments.of(
            TaskStop.Trigger.CHECKS,
            "success",
            Optional.of(new FlowReports.Landed(TaskStatus.CI_POLLING, TaskStatus.REVIEWED)),
            true),
        Arguments.of(TaskStop.Trigger.INFRA, "running", Optional.empty(), true),
        Arguments.of(TaskStop.Trigger.INFRA, "failed", Optional.empty(), false));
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
    reports
        .reconcile(
            "ABC-42",
            Reconciler.Budgets.uniform(Duration.ofMinutes(5)),
            Arbiter.Profile.OFF,
            () -> false)
        .landed();

    Optional<FlowReports.Landed> second =
        reports
            .reconcile(
                "ABC-42",
                Reconciler.Budgets.uniform(Duration.ofMinutes(5)),
                Arbiter.Profile.OFF,
                () -> false)
            .landed();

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

    Optional<FlowReports.Landed> landed =
        reports
            .reconcile(
                "ABC-42",
                Reconciler.Budgets.uniform(Duration.ofMinutes(5)),
                Arbiter.Profile.OFF,
                () -> false)
            .landed();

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

  @Test
  void handsDeployedTaskBackWithTheRedLineWhereItsDeployIsHeldByRedPipeline() {
    TaskState red =
        TaskState.builder("proj", "/wt", TaskStatus.DEPLOYED)
            .message("red pipeline on the deploy commit: web 01234567")
            .deployment(
                Deployment.defaults()
                    .withTargets(
                        List.of(
                            Deployment.Target.of("web", "dev")
                                .withMerge("0123456789abcdef")
                                .withConflict(Conflict.of(Deployment.Cause.RED_PIPELINE, 1)))))
            .build();
    AtomicReference<TaskState> written = new AtomicReference<>();
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          written.set(write.apply(reducer, red));
          return true;
        });

    Optional<FlowReports.Landed> landed =
        reports
            .reconcile(
                "ABC-42",
                Reconciler.Budgets.uniform(Duration.ofMinutes(5)),
                Arbiter.Profile.OFF,
                () -> false)
            .landed();

    assertThat(landed)
        .contains(new FlowReports.Landed(TaskStatus.DEPLOYED, TaskStatus.DEPLOY_CONFLICT));
    assertThat(written.get().standing().message())
        .isEqualTo("red pipeline on the deploy commit: web 01234567");
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("conflictsNotHeldByRedPipeline")
  void keepsDeployedTaskLiveWhereNoRedPipelineHoldsItsDeploy(Deployment.Target target) {
    TaskState live =
        TaskState.builder("proj", "/wt", TaskStatus.DEPLOYED)
            .deployment(Deployment.defaults().withTargets(List.of(target)))
            .build();
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          return write.apply(reducer, live) != null;
        });

    Optional<FlowReports.Landed> landed =
        reports
            .reconcile(
                "ABC-42",
                Reconciler.Budgets.uniform(Duration.ofMinutes(5)),
                Arbiter.Profile.OFF,
                () -> false)
            .landed();

    assertThat(landed).isEmpty();
  }

  static Stream<Arguments> conflictsNotHeldByRedPipeline() {
    Deployment.Target merged = Deployment.Target.of("web", "dev").withMerge("0123456789abcdef");
    return Stream.of(
        Arguments.of(merged),
        Arguments.of(merged.withConflict(Conflict.of(Deployment.Cause.MERGE, 1))),
        Arguments.of(merged.withConflict(Conflict.of(Deployment.Cause.REVERT, 1))));
  }

  @ParameterizedTest(name = "{0} conflict lands {1}")
  @MethodSource("deployConflictsAfterLaterGreenPipeline")
  void landsDeployedOnTheTickAfterLaterGreenPipelineOnlyWhereRedPipelineHeldTheConflict(
      Deployment.Cause cause, TaskStatus landsOn) {
    AtomicReference<TaskState> stored =
        new AtomicReference<>(
            TaskState.builder("proj", "/wt", TaskStatus.DEPLOY_CONFLICT)
                .report(AgentReport.QUESTION)
                .deployment(
                    Deployment.defaults()
                        .withTargets(
                            List.of(
                                Deployment.Target.of("web", "dev")
                                    .withMerge("0123456789abcdef")
                                    .withConflict(Conflict.of(cause, 1)))))
                .build());
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          stored.set(write.apply(reducer, stored.get()));
          return true;
        });
    reports.deployRedDisproved(
        "ABC-42",
        new Generation(Generation.Kind.DEPLOY_COMMIT, "web@0123456789abcdef"),
        "deployed to dev");

    reports
        .reconcile(
            "ABC-42",
            Reconciler.Budgets.uniform(Duration.ofMinutes(5)),
            Arbiter.Profile.OFF,
            () -> false)
        .landed();

    assertThat(stored.get().standing().status()).isEqualTo(landsOn);
  }

  static Stream<Arguments> deployConflictsAfterLaterGreenPipeline() {
    return Stream.of(
        Arguments.of(Deployment.Cause.RED_PIPELINE, TaskStatus.DEPLOYED),
        Arguments.of(Deployment.Cause.MERGE, TaskStatus.DEPLOY_CONFLICT),
        Arguments.of(Deployment.Cause.REVERT, TaskStatus.DEPLOY_CONFLICT));
  }

  @Test
  void clearsTheConflictsQuestionWhereTheTickLandsDeployedAfterLaterGreenPipeline() {
    TaskState freed =
        TaskState.builder("proj", "/wt", TaskStatus.DEPLOY_CONFLICT)
            .report(AgentReport.QUESTION)
            .message("deployed to dev")
            .deployment(
                Deployment.defaults()
                    .withTargets(
                        List.of(Deployment.Target.of("web", "dev").withMerge("0123456789abcdef"))))
            .build();
    AtomicReference<TaskState> written = new AtomicReference<>();
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          written.set(write.apply(reducer, freed));
          return true;
        });

    reports
        .reconcile(
            "ABC-42",
            Reconciler.Budgets.uniform(Duration.ofMinutes(5)),
            Arbiter.Profile.OFF,
            () -> false)
        .landed();

    assertThat(written.get().standing().report()).isEqualTo(AgentReport.PLAIN);
    assertThat(written.get().standing().message()).isEqualTo("deployed to dev");
  }
}
