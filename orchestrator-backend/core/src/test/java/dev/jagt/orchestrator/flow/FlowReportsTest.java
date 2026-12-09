package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.TestDeployedTargetsTaskBuilder.deployedTask;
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
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.RoleRecord;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;

class FlowReportsTest {

  private final TaskReducer reducer =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {});

  private final ArgumentCaptor<BiFunction<TaskReducer, TaskState, TaskState>> write =
      ArgumentCaptor.captor();

  private final Deployment.Target mergedWeb =
      Deployment.Target.of("web", "dev").withMerge("0123456789abcdef");

  private final ReducingStore stateService = mock(ReducingStore.class);

  private final FlowReports reports = TestFlowReportsBuilder.reports().build(stateService);

  private final StandingClaims claims = TestFlowReportsBuilder.reports().claims(stateService);

  private final DeployReports deploys = TestFlowReportsBuilder.reports().deploys(stateService);

  @Nested
  class WaitingAndRefusals {

    @Test
    void letsTaskSayItIsWaitingOnTheHuman() {
      when(stateService.reduce(eq("ABC-1"), any())).thenReturn(true);

      reports.report("ABC-1", TaskStatus.REVIEW_PENDING, "widget fixed");

      verify(stateService).reduce(eq("ABC-1"), write.capture());
      assertThat(
              write
                  .getValue()
                  .apply(
                      reducer, TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build())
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
                    reducer,
                    TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build()));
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
      AtomicReference<TaskState> written = new AtomicReference<>();
      when(stateService.reduce(eq("ABC-1"), any()))
          .thenAnswer(call -> {
            BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
            written.set(
                write.apply(
                    reducer,
                    TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
                        .ticket(tb -> tb.openedBy(ActionOrigin.TRACKER))
                        .gate(gb -> gb.planGate(PlanGate.CLOSED))
                        .build()));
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
              .mrUrl("https://host.invalid/p/1")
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

  @Nested
  class HeldStatusAndHandBack {

    @Test
    void leavesTheLineToTheHeldStatusOnceItsQuestionIsBehind() {
      when(stateService.reduce(eq("ABC-1"), any())).thenReturn(true);

      reports.report("ABC-1", TaskStatus.IN_PROGRESS, "resolving the merge");

      verify(stateService).reduce(eq("ABC-1"), write.capture());
      TaskState after =
          write
              .getValue()
              .apply(
                  reducer,
                  TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT)
                      .standing(sb ->
                          sb.message("keep both sides of Foo.java?").report(AgentReport.QUESTION))
                      .build());
      assertThat(after.standing().message()).isNull();
      assertThat(after.standing().report()).isEqualTo(AgentReport.PLAIN);
    }

    @Test
    void recordsTheRequestLinkInTheSameWriteAsTheStatusThatNeedsIt() {
      when(stateService.reduce(eq("ABC-1"), any())).thenReturn(true);

      reports.report(
          "ABC-1",
          TaskStatus.CI_POLLING,
          AgentReport.PLAIN,
          "review request: http://host/1",
          (_, task) -> task.withMrUrl("http://host/1", 2_000));

      verify(stateService).reduce(eq("ABC-1"), write.capture());
      TaskState after =
          write
              .getValue()
              .apply(reducer, TaskStateBuilder.of("proj", "/wt", TaskStatus.SHIPPING).build());
      assertThat(after.standing().status()).isEqualTo(TaskStatus.CI_POLLING);
      assertThat(after.placement().mrUrl()).isEqualTo("http://host/1");
    }

    @Test
    void answersTrueAndTheStatusItFoundAndLeftWhenTheReportWasWritten() {
      when(stateService.reduce(eq("ABC-1"), any()))
          .thenAnswer(call -> {
            BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
            return write.apply(
                    reducer, TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build())
                != null;
          });

      boolean accepted = reports.report("ABC-1", TaskStatus.REVIEW_PENDING, "widget fixed");
      var landed =
          reports.report(
              "ABC-1",
              TaskStatus.REVIEW_PENDING,
              AgentReport.PLAIN,
              "widget fixed",
              (_, task) -> task);

      assertThat(accepted).isTrue();
      assertThat(landed)
          .contains(new FlowReports.Landed(TaskStatus.IN_PROGRESS, TaskStatus.REVIEW_PENDING));
    }

    @Test
    void answersFalseWhenTheTaskWasNotThereToWriteTheReportOn() {
      when(stateService.reduce(eq("ABC-1"), any())).thenReturn(false);

      assertThat(reports.report("ABC-1", TaskStatus.REVIEW_PENDING, "widget fixed")).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"PLAIN, widget fixed, VERIFYING", "QUESTION, which widget?, REVIEW_PENDING"})
    void holdsHandBackForTheOwedVerificationUnlessTheSessionAsks(
        AgentReport report, String message, TaskStatus lands) {
      when(stateService.reduce(eq("ABC-1"), any()))
          .thenAnswer(call -> {
            BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
            return write.apply(
                    reducer, TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build())
                != null;
          });

      var landed =
          reports.report(
              "ABC-1", TaskStatus.REVIEW_PENDING, report, message, (_, task) -> task, _ -> true);

      assertThat(landed).contains(new FlowReports.Landed(TaskStatus.IN_PROGRESS, lands));
    }

    @Test
    void tellsTheSessionWhyItsReportWasRefusedInTheStatusItIsIn() {
      when(stateService.reduce(eq("ABC-1"), any()))
          .thenAnswer(call -> {
            BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
            return write.apply(
                    reducer, TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build())
                != null;
          });

      assertThatThrownBy(() -> reports.report("ABC-1", TaskStatus.PLAN_PENDING, "a plan"))
          .isInstanceOf(Refusal.class)
          .hasMessageContaining("already REVIEW_PENDING");
    }

    @Test
    void holdsDeployedTaskWhoseSessionLeavesBeforeTheDeployPipelineReadGreen() {
      TaskState deployed = deployedTask(mergedWeb).build();
      AtomicReference<TaskState> written = new AtomicReference<>();
      when(stateService.reduce(eq("ABC-1"), any()))
          .thenAnswer(call -> {
            BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
            written.set(write.apply(reducer, deployed));
            return true;
          });

      assertThatThrownBy(
              () -> reports.report("ABC-1", TaskStatus.IN_PROGRESS, "dev does not compile"))
          .isInstanceOf(Refusal.class)
          .hasMessageContaining("the deploy is undecided");
      assertThat(written.get().standing().status()).isEqualTo(TaskStatus.DEPLOYED);
    }

    @Test
    void holdsDeployedTaskWhoseSessionLeavesWhileAcceptanceReadsTheDeploy() {
      TaskState deployed =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
              .work(wb ->
                  wb.deployment(
                      Deployment.defaults().withTargets(java.util.List.of(mergedWeb.withGreen()))))
              .build()
              .withWork(w ->
                  w.withRole(
                      Checkers.ACCEPTANCE,
                      RoleRecord.defaults().withReading("web@0123456789abcdef")));
      when(stateService.reduce(eq("ABC-1"), any()))
          .thenAnswer(call -> {
            BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
            return write.apply(reducer, deployed) != null;
          });

      assertThatThrownBy(
              () -> reports.report("ABC-1", TaskStatus.IN_PROGRESS, "dev does not compile"))
          .isInstanceOf(Refusal.class)
          .hasMessageContaining("a checker is still reading it");
    }

    @Test
    void letsSessionLeaveDeployedOnceTheDeployPipelineReadGreen() {
      TaskState deployed = deployedTask(mergedWeb.withGreen()).build();
      AtomicReference<TaskState> written = new AtomicReference<>();
      when(stateService.reduce(eq("ABC-1"), any()))
          .thenAnswer(call -> {
            BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
            written.set(write.apply(reducer, deployed));
            return true;
          });

      reports.report("ABC-1", TaskStatus.IN_PROGRESS, "the change fails its check");

      assertThat(written.get().standing().status()).isEqualTo(TaskStatus.IN_PROGRESS);
    }
  }

  @Nested
  class DeployReads {

    @ParameterizedTest
    @EnumSource(
        value = AgentReport.class,
        names = {"QUESTION", "PERMISSION"})
    void refusesQuestionThatParksAtCiPolling(AgentReport asked) {
      when(stateService.reduce(eq("ABC-1"), any()))
          .thenAnswer(call -> {
            BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
            return write.apply(
                    reducer, TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build())
                != null;
          });

      assertThatThrownBy(() -> reports.report("ABC-1", TaskStatus.CI_POLLING, asked, "which one?"))
          .isInstanceOf(Refusal.class)
          .hasMessageContaining("report REVIEW_PENDING with your question");
    }

    @Test
    void landsQuestionReportedAtReviewPendingFromCiPolling() {
      AtomicReference<TaskState> written = new AtomicReference<>();
      when(stateService.reduce(eq("ABC-1"), any()))
          .thenAnswer(call -> {
            BiFunction<TaskReducer, TaskState, TaskState> write = call.getArgument(1);
            written.set(
                write.apply(
                    reducer, TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build()));
            return true;
          });

      reports.report("ABC-1", TaskStatus.REVIEW_PENDING, AgentReport.QUESTION, "which one?");

      assertThat(written.get().standing().status()).isEqualTo(TaskStatus.REVIEW_PENDING);
    }

    @Test
    void dropsRedDeployReadTakenBeforeTheFixLandedOnTheDeployBranch() {
      TaskState fixed =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
              .work(wb -> wb.deployment(Deployment.defaults().withTargets(List.of(mergedWeb))))
              .build();

      deploys.deployRed(
          "ABC-1",
          new Generation(Generation.Kind.DEPLOY_COMMIT, "web@aaaa"),
          "web",
          "deploy pipeline red");

      verify(stateService).reduce(eq("ABC-1"), write.capture());
      assertThat(write.getValue().apply(reducer, fixed)).isEqualTo(fixed);
    }

    @Test
    void dropsGreenDeployReadTakenBeforeTheFixLandedOnTheDeployBranch() {
      TaskState fixed =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
              .work(wb -> wb.deployment(Deployment.defaults().withTargets(List.of(mergedWeb))))
              .build();

      deploys.deployGreen("ABC-1", new Generation(Generation.Kind.DEPLOY_COMMIT, "web@aaaa"));

      verify(stateService).reduce(eq("ABC-1"), write.capture());
      assertThat(write.getValue().apply(reducer, fixed)).isEqualTo(fixed);
    }

    @Test
    void dropsBareDeployReadTakenBeforeTheFixLandedOnTheDeployBranch() {
      TaskState fixed =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
              .work(wb -> wb.deployment(Deployment.defaults().withTargets(List.of(mergedWeb))))
              .build();

      deploys.deployBare(
          "ABC-1", new Generation(Generation.Kind.DEPLOY_COMMIT, "web@aaaa"), List.of("web"));

      verify(stateService).reduce(eq("ABC-1"), write.capture());
      assertThat(write.getValue().apply(reducer, fixed)).isEqualTo(fixed);
    }

    @Test
    void dropsUnlistedDeployReadTakenBeforeTheFixLandedOnTheDeployBranch() {
      TaskState fixed =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
              .work(wb -> wb.deployment(Deployment.defaults().withTargets(List.of(mergedWeb))))
              .build();

      deploys.deployReadOn(
          "ABC-1", new Generation(Generation.Kind.DEPLOY_COMMIT, "web@aaaa"), "web");

      verify(stateService).reduce(eq("ABC-1"), write.capture());
      assertThat(write.getValue().apply(reducer, fixed)).isEqualTo(fixed);
    }

    @Test
    void writesTheLineTheDeployedTaskWaitsOnWithoutHistoryStep() {
      TaskState deployed = TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build();
      deploys.deployLine(
          "ABC-1", new Generation(Generation.Kind.DEPLOY_COMMIT, ""), "waiting on its pipeline");

      verify(stateService).reduce(eq("ABC-1"), write.capture());
      TaskState said = write.getValue().apply(reducer, deployed);
      assertThat(said.standing().message()).isEqualTo("waiting on its pipeline");
      assertThat(said.standing().history()).hasSameSizeAs(deployed.standing().history());
    }

    @Test
    void leavesTheLineOfTaskNotLiveOnTheDeployBranch() {
      deploys.deployLine(
          "ABC-1", new Generation(Generation.Kind.DEPLOY_COMMIT, ""), "waiting on its pipeline");

      verify(stateService).reduce(eq("ABC-1"), write.capture());
      TaskState working = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();
      assertThat(write.getValue().apply(reducer, working)).isSameAs(working);
    }

    @Test
    void leavesDeployedTaskDeployedWithTheRedLineForTheTickToHandBack() {
      deploys.deployRed(
          "ABC-1",
          new Generation(Generation.Kind.DEPLOY_COMMIT, "web@0123456789abcdef"),
          "web",
          "deploy pipeline red");

      verify(stateService).reduce(eq("ABC-1"), write.capture());
      TaskState read =
          write
              .getValue()
              .apply(
                  reducer,
                  TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
                      .work(wb ->
                          wb.deployment(Deployment.defaults().withTargets(List.of(mergedWeb))))
                      .build());
      assertThat(read.standing().status()).isEqualTo(TaskStatus.DEPLOYED);
      assertThat(read.standing().message()).isEqualTo("deploy pipeline red");
    }
  }

  @Nested
  class RedPipeline {

    @Test
    void leavesDeployAlreadyStandingInConflictAsItIs() {
      deploys.deployRed(
          "ABC-1",
          new Generation(Generation.Kind.DEPLOY_COMMIT, "web@0123456789abcdef"),
          "web",
          "deploy pipeline red");

      verify(stateService).reduce(eq("ABC-1"), write.capture());
      TaskState conflicted =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
              .work(wb ->
                  wb.deployment(
                      Deployment.defaults()
                          .withTargets(
                              List.of(
                                  mergedWeb.withConflict(Conflict.of(Deployment.Cause.MERGE, 1))))))
              .build();
      assertThat(write.getValue().apply(reducer, conflicted)).isSameAs(conflicted);
    }

    @Test
    void recordsTheRedPipelineAsTheCauseTheDeployWaitsOn() {
      deploys.deployRed(
          "ABC-1", new Generation(Generation.Kind.DEPLOY_COMMIT, ""), "web", "deploy pipeline red");

      verify(stateService).reduce(eq("ABC-1"), write.capture());
      Deployment recorded =
          Deployment.defaults()
              .withTargets(java.util.List.of(Deployment.Target.of("web", "dev").withPushedAt(5)));
      TaskState handed =
          write
              .getValue()
              .apply(
                  reducer,
                  TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
                      .work(wb -> wb.deployment(recorded))
                      .build());
      assertThat(
              Objects.requireNonNull(
                      Objects.requireNonNull(handed.work().deployment())
                          .conflictedTarget()
                          .get()
                          .progress()
                          .conflict())
                  .cause())
          .isEqualTo(Deployment.Cause.RED_PIPELINE);
    }

    @Test
    void recordsRedPipelineHoldEndedWithItsLineAndLandsNoStatus() {
      deploys.deployRedDisproved(
          "ABC-1",
          new Generation(Generation.Kind.DEPLOY_COMMIT, "web@0123456789abcdef"),
          "deployed to dev");

      verify(stateService).reduce(eq("ABC-1"), write.capture());
      Deployment held =
          Deployment.defaults()
              .withTargets(
                  java.util.List.of(
                      mergedWeb.withConflict(Conflict.of(Deployment.Cause.RED_PIPELINE, 1))));
      TaskState recorded =
          write
              .getValue()
              .apply(
                  reducer,
                  TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT)
                      .work(wb -> wb.deployment(held))
                      .build());
      assertThat(recorded.standing().status()).isEqualTo(TaskStatus.DEPLOY_CONFLICT);
      assertThat(recorded.standing().message()).isEqualTo("deployed to dev");
      assertThat(Objects.requireNonNull(recorded.work().deployment()).heldByRedPipeline())
          .isFalse();
    }

    @Test
    void keepsRedPipelineHoldWhereTheFixLandedAfterTheLaterPipelineWasRead() {
      deploys.deployRedDisproved(
          "ABC-1", new Generation(Generation.Kind.DEPLOY_COMMIT, "web@aaaa"), "deployed to dev");

      verify(stateService).reduce(eq("ABC-1"), write.capture());
      Deployment held =
          Deployment.defaults()
              .withTargets(
                  java.util.List.of(
                      mergedWeb.withConflict(Conflict.of(Deployment.Cause.RED_PIPELINE, 1))));
      TaskState conflicted =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT)
              .work(wb -> wb.deployment(held))
              .build();
      assertThat(write.getValue().apply(reducer, conflicted)).isEqualTo(conflicted);
    }

    @Test
    void leavesConflictOfMergeStandingWhateverTheDeployBranchPipelinesSay() {
      deploys.deployRedDisproved(
          "ABC-1",
          new Generation(Generation.Kind.DEPLOY_COMMIT, "web@0123456789abcdef"),
          "deployed to dev");

      verify(stateService).reduce(eq("ABC-1"), write.capture());
      Deployment held =
          Deployment.defaults()
              .withTargets(
                  java.util.List.of(
                      mergedWeb.withConflict(Conflict.of(Deployment.Cause.MERGE, 1))));
      TaskState conflicted =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT)
              .work(wb -> wb.deployment(held))
              .build();
      assertThat(write.getValue().apply(reducer, conflicted)).isSameAs(conflicted);
    }

    @Test
    void recordsNoRedOnTaskNotLiveOnTheDeployBranch() {
      deploys.deployRed(
          "ABC-1", new Generation(Generation.Kind.DEPLOY_COMMIT, ""), "web", "deploy pipeline red");

      verify(stateService).reduce(eq("ABC-1"), write.capture());
      TaskState reverted = TaskStateBuilder.of("proj", "/wt", TaskStatus.REVERTED).build();
      assertThat(write.getValue().apply(reducer, reverted)).isSameAs(reverted);
    }
  }
}
