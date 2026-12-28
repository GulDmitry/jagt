package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ReconciliationsTickReplayAndDeployTest {

  private final TaskReducer reducer =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});
  private final ReducingStore store = mock(ReducingStore.class);
  private final Reconciliations reconciliations =
      TestFlowReportsBuilder.reports().withMillis(5_000_000).reconciliations(store);
  private final DeployReports deploys =
      TestFlowReportsBuilder.reports().withMillis(5_000_000).deploys(store);

  @Test
  void secondTickLandsNothing() {
    AtomicReference<TaskState> stored =
        new AtomicReference<>(
            TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
                .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
                .build()
                .withChecks(c ->
                    c.toBuilder()
                        .pipelineStatus("success")
                        .checksTip("aaa")
                        .headTip("aaa")
                        .unresolvedThreads(0)
                        .build()));
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          stored.set(write.apply(reducer, stored.get()));
          return true;
        });
    reconciliations
        .reconcile(
            "ABC-42", Budgets.uniform(Duration.ofMinutes(5)), Arbiter.Profile.OFF, () -> false)
        .landed();

    Optional<FlowReports.Landed> second =
        reconciliations
            .reconcile(
                "ABC-42", Budgets.uniform(Duration.ofMinutes(5)), Arbiter.Profile.OFF, () -> false)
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
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withRequests(r -> r.withMrUrl("http://mr/1", 1_000))
            .withChecks(c -> c.withHead("aaa"))
            .withChecks(c -> c.withChecksRead("success", "aaa"))
            .withChecks(c -> c.withUnresolvedThreads(0))
            .withWork(w ->
                w.withTurn(Turn.none().relayed("answer", "retry the failed job", "", 1_000_000)))
            .withWork(w -> w.withSession(session));
    AtomicReference<TaskState> written = new AtomicReference<>();
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          written.set(write.apply(reducer, relayed));
          return true;
        });
    Reconciliations reconciliations =
        TestFlowReportsBuilder.reports().withMillis(now).reconciliations(store);

    Optional<FlowReports.Landed> landed =
        reconciliations
            .reconcile(
                "ABC-42", Budgets.uniform(Duration.ofMinutes(5)), Arbiter.Profile.OFF, () -> false)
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
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
            .standing(sb -> sb.message("red pipeline on the deploy commit: web 01234567"))
            .work(wb ->
                wb.deployment(
                    Deployment.defaults()
                        .withTargets(
                            List.of(
                                Deployment.Target.of("web", "dev")
                                    .withMerge("0123456789abcdef")
                                    .withConflict(Conflict.of(Deployment.Cause.RED_PIPELINE, 1))))))
            .build();
    AtomicReference<TaskState> written = new AtomicReference<>();
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          written.set(write.apply(reducer, red));
          return true;
        });

    Optional<FlowReports.Landed> landed =
        reconciliations
            .reconcile(
                "ABC-42", Budgets.uniform(Duration.ofMinutes(5)), Arbiter.Profile.OFF, () -> false)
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
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
            .work(wb -> wb.deployment(Deployment.defaults().withTargets(List.of(target))))
            .build();
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          return write.apply(reducer, live) != null;
        });

    Optional<FlowReports.Landed> landed =
        reconciliations
            .reconcile(
                "ABC-42", Budgets.uniform(Duration.ofMinutes(5)), Arbiter.Profile.OFF, () -> false)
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
            TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT)
                .standing(sb -> sb.report(AgentReport.QUESTION))
                .work(wb ->
                    wb.deployment(
                        Deployment.defaults()
                            .withTargets(
                                List.of(
                                    Deployment.Target.of("web", "dev")
                                        .withMerge("0123456789abcdef")
                                        .withConflict(Conflict.of(cause, 1))))))
                .build());
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          stored.set(write.apply(reducer, stored.get()));
          return true;
        });
    deploys.deployRedDisproved(
        "ABC-42",
        new Generation(Generation.Kind.DEPLOY_COMMIT, "web@0123456789abcdef"),
        "deployed to dev");

    reconciliations
        .reconcile(
            "ABC-42", Budgets.uniform(Duration.ofMinutes(5)), Arbiter.Profile.OFF, () -> false)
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
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT)
            .standing(sb -> sb.report(AgentReport.QUESTION).message("deployed to dev"))
            .work(wb ->
                wb.deployment(
                    Deployment.defaults()
                        .withTargets(
                            List.of(
                                Deployment.Target.of("web", "dev").withMerge("0123456789abcdef")))))
            .build();
    AtomicReference<TaskState> written = new AtomicReference<>();
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          written.set(write.apply(reducer, freed));
          return true;
        });

    reconciliations
        .reconcile(
            "ABC-42", Budgets.uniform(Duration.ofMinutes(5)), Arbiter.Profile.OFF, () -> false)
        .landed();

    assertThat(written.get().standing().report()).isEqualTo(AgentReport.PLAIN);
    assertThat(written.get().standing().message()).isEqualTo("deployed to dev");
  }
}
