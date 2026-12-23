package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;

class FlowReportsRefusalsTest {

  private final TaskReducer reducer =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  private final ArgumentCaptor<BiFunction<TaskReducer, TaskState, TaskState>> write =
      ArgumentCaptor.captor();

  private final ReducingStore stateService = mock(ReducingStore.class);

  private final FlowReports reports = TestFlowReportsBuilder.reports().build(stateService);

  private final StandingClaims claims = TestFlowReportsBuilder.reports().claims(stateService);

  @Test
  void letsTaskSayItIsWaitingOnTheHuman() {
    when(stateService.reduce(eq("ABC-1"), any())).thenReturn(true);

    reports.report("ABC-1", TaskStatus.REVIEW_PENDING, "widget fixed");

    verify(stateService).reduce(eq("ABC-1"), write.capture());
    assertThat(
            write
                .getValue()
                .apply(reducer, TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build())
                .standing()
                .status())
        .isEqualTo(TaskStatus.REVIEW_PENDING);
  }

  @Test
  void landsNoReportOnTaskWhoseStatusMovedOnSinceItWasRead() {
    TaskState read = TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build();
    TaskState live = read.withStatus(TaskStatus.SHIPPING, null, 6_000);
    AtomicReference<TaskState> written = new AtomicReference<>();
    when(stateService.reduce(eq("ABC-1"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          written.set(write.apply(reducer, live));
          return true;
        });

    StandingClaims.Claimed claimed =
        claims.reportWhileStanding(
            "ABC-1", read, TaskStatus.IN_PROGRESS, AgentReport.PLAIN, "not ready", task -> task);

    assertThat(claimed).isEqualTo(StandingClaims.Claimed.MOVED_ON);
    assertThat(written.get()).isSameAs(live);
  }

  @Test
  void landsTheReportOnTaskStillWhereItWasRead() {
    TaskState read = TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build();
    AtomicReference<TaskState> written = new AtomicReference<>();
    when(stateService.reduce(eq("ABC-1"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          written.set(write.apply(reducer, read));
          return true;
        });

    StandingClaims.Claimed claimed =
        claims.reportWhileStanding(
            "ABC-1", read, TaskStatus.IN_PROGRESS, AgentReport.PLAIN, "not ready", task -> task);

    assertThat(claimed).isEqualTo(StandingClaims.Claimed.LANDED);
    assertThat(written.get().standing().status()).isEqualTo(TaskStatus.IN_PROGRESS);
  }

  @Test
  void refusesToLetTaskTalkItselfOntoSharedBranch() {
    assertThatThrownBy(() -> reports.report("ABC-1", TaskStatus.DEPLOYED, "merged"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("DEPLOYED")
        .hasMessageContaining("jagt's to set");
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"REVIEWED", "APPROVED"})
  void refusesSessionThatReportsItsOwnReviewVerdict(TaskStatus verdict) {
    assertThatThrownBy(() -> reports.report("ABC-1", verdict, "lgtm"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("jagt's to set");
  }

  @Test
  void countsReportTheTasksStatusForbidsOnTheTask() {
    AtomicReference<TaskState> written = new AtomicReference<>();
    when(stateService.reduce(eq("ABC-1"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          written.set(
              write.apply(
                  reducer, TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build()));
          return true;
        });

    assertThatThrownBy(() -> reports.report("ABC-1", TaskStatus.PLAN_PENDING, "a plan"))
        .isInstanceOf(IllegalArgumentException.class);

    assertThat(written.get().standing().status()).isEqualTo(TaskStatus.REVIEW_PENDING);
    assertThat(written.get().gate().refusals())
        .containsExactly(Map.entry(RefusalKind.STATUS_REPORT, 1));
  }

  @Test
  void countsNoPlanReportOnTaskWhoseGateIsJagts() {
    TaskState trackerTask =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .ticket(tb -> tb.openedBy(ActionOrigin.TRACKER))
            .gate(gb -> gb.planGate(PlanGate.CLOSED))
            .build();
    AtomicReference<TaskState> written = new AtomicReference<>();
    when(stateService.reduce(eq("ABC-1"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          written.set(write.apply(reducer, trackerTask));
          return true;
        });

    assertThatThrownBy(() -> reports.requireNoPlanAllowed("ABC-1")).isInstanceOf(Refusal.class);

    assertThat(written.get().gate().refusals())
        .containsExactly(Map.entry(RefusalKind.STATUS_REPORT, 1));
  }

  @Test
  void refusesHandBackEndingShipTurnOfTaskWhoseRequestIsOpen() {
    TaskState shipping =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.SHIPPING)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("https://host.invalid/p/1")))
            .build()
            .withWork(w -> w.withTurn(new Turn("ship", 6, "d", 6_000, Map.of(), List.of())));
    AtomicReference<TaskState> written = new AtomicReference<>();
    when(stateService.reduce(eq("ABC-1"), any()))
        .thenAnswer(call -> {
          BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
          written.set(write.apply(reducer, shipping));
          return true;
        });

    assertThatThrownBy(() ->
            reports.report(
                "ABC-1",
                TaskStatus.REVIEW_PENDING,
                AgentReport.PLAIN,
                "nothing to commit, CI green",
                (_, next) -> next,
                _ -> true))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("CI_POLLING");
    assertThat(written.get().standing().status()).isEqualTo(TaskStatus.SHIPPING);
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"REVERTED", "DEPLOY_CONFLICT"})
  void keepsTheLineOfStatusHumanHoldsWhenItsSessionReports(TaskStatus held) {
    when(stateService.reduce(eq("ABC-1"), any())).thenReturn(true);

    reports.report("ABC-1", TaskStatus.IN_PROGRESS, AgentReport.NO_CHANGES, "clean worktree");

    verify(stateService).reduce(eq("ABC-1"), write.capture());
    TaskState after =
        write
            .getValue()
            .apply(
                reducer,
                TaskStateBuilder.of("proj", "/wt", held)
                    .standing(sb -> sb.message("deploy ABC-1: conflict in Foo.java"))
                    .build());
    assertThat(after.standing().status()).isEqualTo(held);
    assertThat(after.standing().message()).isEqualTo("deploy ABC-1: conflict in Foo.java");
  }

  @Test
  void putsQuestionOnTheCardOfStatusHumanHolds() {
    when(stateService.reduce(eq("ABC-1"), any())).thenReturn(true);

    reports.report(
        "ABC-1", TaskStatus.IN_PROGRESS, AgentReport.QUESTION, "keep both sides of Foo.java?");

    verify(stateService).reduce(eq("ABC-1"), write.capture());
    TaskState after =
        write
            .getValue()
            .apply(
                reducer,
                TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT)
                    .standing(sb -> sb.message("deploy ABC-1: conflict in Foo.java"))
                    .build());
    assertThat(after.standing().message()).isEqualTo("keep both sides of Foo.java?");
    assertThat(after.standing().report()).isEqualTo(AgentReport.QUESTION);
  }
}
