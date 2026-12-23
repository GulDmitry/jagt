package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.time.Duration;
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

class ReconciliationsTickLandingTest {

  private final TaskReducer reducer =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});
  private final ReducingStore store = mock(ReducingStore.class);
  private final FlowReports reports =
      TestFlowReportsBuilder.reports().withMillis(5_000_000).build(store);
  private final Reconciliations reconciliations =
      TestFlowReportsBuilder.reports().withMillis(5_000_000).reconciliations(store);

  @ParameterizedTest(name = "approved={0}")
  @ValueSource(booleans = {true, false})
  void keepsInProgressWhileTheWorktreeHoldsUnshippedWorkBehindGreenChecks(boolean approved) {
    TaskState green =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
            .round(rb -> rb.approved(approved))
            .build()
            .withChecks(c ->
                c.toBuilder()
                    .pipelineStatus("success")
                    .checksTip("aaa")
                    .headTip("aaa")
                    .unresolvedThreads(0)
                    .build());
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          return write.apply(reducer, green) != null;
        });

    Optional<FlowReports.Landed> landed =
        reconciliations
            .reconcile(
                "ABC-42", Budgets.uniform(Duration.ofMinutes(5)), Arbiter.Profile.OFF, () -> true)
            .landed();

    assertThat(landed).isEmpty();
  }

  @Test
  void asksNoWorktreeWhenTheLandingIsNotOnTheRequestsStatus() {
    TaskState red =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
            .build()
            .withChecks(c ->
                c.toBuilder().pipelineStatus("failed").checksTip("aaa").headTip("aaa").build());
    BooleanSupplier unshipped = mock(BooleanSupplier.class);
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          return write.apply(reducer, red) != null;
        });

    reconciliations
        .reconcile("ABC-42", Budgets.uniform(Duration.ofMinutes(5)), Arbiter.Profile.OFF, unshipped)
        .landed();

    verifyNoInteractions(unshipped);
  }

  @ParameterizedTest(name = "{0} {1} approved={2} lands {3}")
  @MethodSource("greenSilences")
  void landsWhereChecksApprovalAndThreadsSay(
      TaskStatus standing, String checks, boolean approved, TaskStatus landsOn, String line) {
    TaskState green =
        TaskStateBuilder.of("proj", "/wt", standing)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
            .round(rb -> rb.approved(approved))
            .build()
            .withChecks(c ->
                c.toBuilder()
                    .pipelineStatus(checks)
                    .checksTip("aaa")
                    .headTip("aaa")
                    .unresolvedThreads(0)
                    .build());
    AtomicReference<TaskState> written = new AtomicReference<>();
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          written.set(write.apply(reducer, green));
          return true;
        });

    Optional<FlowReports.Landed> landed =
        reconciliations
            .reconcile(
                "ABC-42", Budgets.uniform(Duration.ofMinutes(5)), Arbiter.Profile.OFF, () -> false)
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
            TaskStateBuilder.of("proj", "/wt", standing)
                .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
                .build()
                .withChecks(c ->
                    c.toBuilder()
                        .pipelineStatus("success")
                        .checksTip("aaa")
                        .headTip("aaa")
                        .unresolvedThreads(0)
                        .build()));
    AtomicReference<TaskState> written = new AtomicReference<>();
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          written.set(write.apply(reducer, held));
          return true;
        });

    Optional<FlowReports.Landed> landed =
        reconciliations
            .reconcile(
                "ABC-42", Budgets.uniform(Duration.ofMinutes(5)), Arbiter.Profile.OFF, () -> false)
            .landed();

    assertThat(landed).isEmpty();
    assertThat(written.get()).isSameAs(held);
  }

  static Stream<Arguments> factsThatHold() {
    return Stream.of(
        Arguments.of(
            "a thread unresolved",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>) task -> task.withChecks(c -> c.withUnresolvedThreads(2))),
        Arguments.of(
            "threads never read",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>)
                task -> task.withChecks(c -> c.toBuilder().unresolvedThreads(null).build())),
        Arguments.of(
            "checks on another tip",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>) task -> task.withChecks(c -> c.withHead("bbb"))),
        Arguments.of(
            "checks unread",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>)
                task ->
                    task.withChecks(
                        c -> c.toBuilder().pipelineStatus(null).checksTip(null).build())),
        Arguments.of(
            "checks red at IN_PROGRESS",
            TaskStatus.IN_PROGRESS,
            (UnaryOperator<TaskState>)
                task -> task.withChecks(c -> c.withChecksRead("failed", "aaa"))),
        Arguments.of(
            "checks red on a rerun armed",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>)
                task ->
                    task.withChecks(c ->
                        c.withChecksRead("failed", "aaa")
                            .withInfraRetries(
                                List.of(InfraRetry.armed(0, "proj", "u", "j", "r", 1, 2))))),
        Arguments.of(
            "no request",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>) task -> task.withRequests(r -> r.withoutRequest("proj"))),
        Arguments.of(
            "request merged",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>) task -> task.withRepos(r -> r.withMerged("proj", true))),
        Arguments.of(
            "a stop",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>)
                task ->
                    task.withWork(w ->
                        w.withStop(new TaskStop(TaskStop.Trigger.ROUNDS, 2, "rounds running")))),
        Arguments.of(
            "a question",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>)
                task -> task.withStanding(s -> s.withReport(AgentReport.QUESTION))),
        Arguments.of(
            "the session working",
            TaskStatus.CI_POLLING,
            (UnaryOperator<TaskState>)
                task ->
                    task.withWork(w -> w.withSession(Session.defaults().withMovedAt(4_999_000)))),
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
            TaskStateBuilder.of("proj", "/wt", standing)
                .build()
                .withRequests(r -> r.withMrUrl("http://mr/1", 1_000))
                .withChecks(c -> c.withHead("aaa"))
                .withChecks(c -> c.withChecksRead(checks, "aaa"))
                .withChecks(c -> c.withUnresolvedThreads(0)));
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          stored.set(write.apply(reducer, stored.get()));
          return true;
        });
    reports.report("ABC-42", said, "said so");

    reconciliations
        .reconcile(
            "ABC-42", Budgets.uniform(Duration.ofMinutes(5)), Arbiter.Profile.OFF, () -> false)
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
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
            .build()
            .withChecks(c ->
                c.toBuilder()
                    .pipelineStatus(checks)
                    .checksTip("aaa")
                    .headTip("aaa")
                    .unresolvedThreads(0)
                    .build())
            .withWork(w -> w.withStop(new TaskStop(trigger, 2, trigger.reason())));
    AtomicReference<TaskState> written = new AtomicReference<>();
    when(store.reduce(eq("ABC-42"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          written.set(write.apply(reducer, stopped));
          return true;
        });

    Optional<FlowReports.Landed> landed =
        reconciliations
            .reconcile(
                "ABC-42", Budgets.uniform(Duration.ofMinutes(5)), Arbiter.Profile.OFF, () -> false)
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
}
