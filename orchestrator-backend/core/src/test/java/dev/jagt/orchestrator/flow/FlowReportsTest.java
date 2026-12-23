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
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.RoleRecord;
import java.util.List;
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
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  private final ArgumentCaptor<BiFunction<TaskReducer, TaskState, TaskState>> write =
      ArgumentCaptor.captor();

  private final Deployment.Target mergedWeb =
      Deployment.Target.of("web", "dev").withMerge("0123456789abcdef");

  private final ReducingStore stateService = mock(ReducingStore.class);

  private final FlowReports reports = TestFlowReportsBuilder.reports().build(stateService);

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
          (_, task) -> task.withRequests(r -> r.withMrUrl("http://host/1", 2_000)));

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
  class CiPollingQuestions {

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
  }

  @Nested
  class DeployReads {
    private final DeployReports deploys = TestFlowReportsBuilder.reports().deploys(stateService);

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
}
