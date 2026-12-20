package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.TestFlowReportsBuilder.flowReports;
import static dev.jagt.orchestrator.job.TestMasterAnswerTaskBuilder.askingTask;
import static dev.jagt.orchestrator.job.verdict.TestMasterAnswerJobBuilder.masterAnswerJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.flow.FlowReports;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.PanelAnswer;
import dev.jagt.orchestrator.service.master.PanelDecision;
import dev.jagt.orchestrator.service.master.PanelRefused;
import dev.jagt.orchestrator.service.master.PanelUndecided;
import dev.jagt.orchestrator.service.turn.TaskMovedOn;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class MasterAnswerJobTest {

  @TempDir private Path root;

  private ConfigService config;
  private PanelAnswer panel;
  private MasterAnswers answers;
  private StateService state;
  private MasterAnswerJob job;

  @BeforeEach
  void setUp() throws Exception {
    config = mock(ConfigService.class);
    panel = mock(PanelAnswer.class);
    answers = mock(MasterAnswers.class);
    state = stateService().withRoot(root).build();
    when(config.load()).thenReturn(masterAnswerJob().config());
    job = masterAnswerJob().build(state, config, panel, answers);
  }

  @Test
  void answersSessionThatStoppedToAskWhereTheMasterStandsInForTheHuman() {
    TaskState asking = askingTask().build();
    state.putTask("ABC-1", asking);
    when(panel.answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelDecision("keep v2 beside v3", "", Press.NONE));

    job.run();

    verify(answers)
        .decided(
            eq("ABC-1"),
            eq(asking),
            eq("keep v2?"),
            eq(new PanelDecision("keep v2 beside v3", "", Press.NONE)),
            any(),
            any());
  }

  @Test
  void marksNothingUnansweredOnTaskWhoseTurnMovedOnWhileTheMasterRead() {
    state.putTask("ABC-1", askingTask().build());
    when(panel.answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelDecision("keep v2 beside v3", "", Press.NONE));
    when(answers.decided(anyString(), any(), anyString(), any(), any(), any()))
        .thenThrow(new TaskMovedOn("ABC-1"));

    job.run();

    assertThat(state.task("ABC-1").orElseThrow().work().arbiterOrNone().unanswered()).isEmpty();
  }

  @Test
  void changesTheApproachOnceThreeAnswersChangedNothingInTheTree() {
    TaskState asking =
        askingTask()
            .withStatus(TaskStatus.REVIEW_PENDING)
            .withMessage("override the gate?")
            .build();
    state.putTask("ABC-1", asking);
    when(answers.answersOverThisTree(asking)).thenReturn(3);
    when(panel.answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelUndecided("the read returned no findings"));

    job.run();

    verify(panel)
        .answer("ABC-1", asking, "override the gate?", masterAnswerJob().config().arbiter(), true);
  }

  @Test
  void answersNothingForSessionThatIsWorkingAndAsksNothing() {
    state.putTask(
        "ABC-1", askingTask().withMessage("working").withReport(AgentReport.PLAIN).build());

    job.run();

    verify(panel, never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
  }

  @Test
  void asksThePanelOnceAboutQuestionItsAnswerCouldNotBeActedOn() {
    TaskState asking = askingTask().build();
    state.putTask("ABC-1", asking);
    when(panel.answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelUndecided("the read returned no findings"));
    job.run();
    job.run();

    verify(panel, times(1)).answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean());
  }

  @Test
  void namesWhyTheMastersAnswerWasUnusable() {
    state.putTask("ABC-1", askingTask().build());
    when(panel.answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelUndecided("the worktree could not be listed"));
    try (FakeLogCapture log = new FakeLogCapture(MasterAnswerJob.class)) {
      job.run();

      ILoggingEvent unusable =
          assertThat(log.events())
              .filteredOn(ILoggingEvent::getMessage, "master answer unusable")
              .singleElement()
              .actual();
      assertThat(unusable.getKeyValuePairs())
          .anySatisfy(pair -> {
            assertThat(pair.key).isEqualTo("cause");
            assertThat(pair.value).isEqualTo("the worktree could not be listed");
          });
    }
  }

  @Test
  void asksTheMasterAgainToldTheMovesItsCasesAllowWhereItsPressNoCaseAllowedAndStopsNothing() {
    TaskState asking = askingTask().build();
    state.putTask("ABC-1", asking);
    ConfigFile.ArbiterConfig arbiter = masterAnswerJob().config().arbiter();
    PanelDecision deploy = new PanelDecision("deploy it", "", new Press.Move("deploy"));
    PanelDecision ship = new PanelDecision("ship it", "", new Press.Move("ship"));
    when(panel.answer("ABC-1", asking, "keep v2?", arbiter, false)).thenReturn(deploy);
    when(panel.answerAgain(
            "ABC-1", asking, "keep v2?", arbiter, new PanelRefused(false, List.of("ship"))))
        .thenReturn(ship);
    when(answers.decided(eq("ABC-1"), any(), anyString(), eq(deploy), any(), any()))
        .thenReturn(false);
    when(answers.decided(eq("ABC-1"), any(), anyString(), eq(ship), any(), any())).thenReturn(true);
    when(answers.notAllowed(asking, deploy, arbiter)).thenReturn(Optional.of(List.of("ship")));

    job.run();

    verify(answers).decided(eq("ABC-1"), any(), anyString(), eq(ship), any(), any());
    assertThat(state.task("ABC-1").orElseThrow().work().stopped()).isFalse();
  }

  @Test
  void leavesTheQuestionStandingForTheHumanWhereTheSecondAnswerIsRefusedToo() {
    TaskState asking = askingTask().build();
    state.putTask("ABC-1", asking);
    ConfigFile.ArbiterConfig arbiter = masterAnswerJob().config().arbiter();
    PanelDecision deploy = new PanelDecision("deploy it", "", new Press.Move("deploy"));
    when(panel.answer("ABC-1", asking, "keep v2?", arbiter, false)).thenReturn(deploy);
    when(panel.answerAgain(
            "ABC-1", asking, "keep v2?", arbiter, new PanelRefused(false, List.of("ship"))))
        .thenReturn(deploy);
    when(answers.decided(anyString(), any(), anyString(), any(), any(), any())).thenReturn(false);
    when(answers.notAllowed(any(), any(), any())).thenReturn(Optional.of(List.of("ship")));

    job.run();
    job.run();

    verify(panel, times(1)).answer("ABC-1", asking, "keep v2?", arbiter, false);
    verify(panel, times(1))
        .answerAgain(
            "ABC-1", asking, "keep v2?", arbiter, new PanelRefused(false, List.of("ship")));
    TaskState left = state.task("ABC-1").orElseThrow();
    assertThat(left.work().stopped()).isFalse();
    assertThat(left.work().arbiterOrNone().unanswered()).isEqualTo(TurnMarks.asked(left));
  }

  @Test
  void asksThePanelOnceAboutQuestionWhoseAnswerTheSessionRefused() {
    TaskState asking = askingTask().build();
    state.putTask("ABC-1", asking);
    when(panel.answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelDecision("keep v2", "", Press.NONE));
    when(answers.decided(anyString(), any(), anyString(), any(), any(), any())).thenReturn(false);
    job.run();
    job.run();

    verify(panel, times(1)).answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean());
  }

  @Test
  void answersNoRepositoryRequestInProseWhereTheMasterHoldsTheRight() {
    state.putTask(
        "ABC-1",
        askingTask().withMessage("needs the registry").withRepoRequest("registry").build());

    job.run();

    verify(panel, never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
    assertThat(state.task("ABC-1").orElseThrow().work().arbiterOrNone().unanswered())
        .isEqualTo(TurnMarks.asked(state.task("ABC-1").orElseThrow()));
  }

  @Test
  void answersTheSameQuestionAgainWhereTheSessionWorkedSinceTheMasterLeftItUnanswered() {
    final FlowReports reports = flowReports().build(state, new FakeClock());
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    when(panel.answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelUndecided("the read returned no findings"));
    reports.report("ABC-1", TaskStatus.IN_PROGRESS, AgentReport.QUESTION, "keep v2?");
    job.run();
    reports.report("ABC-1", TaskStatus.IN_PROGRESS, AgentReport.PLAIN, "worked on it");
    reports.report("ABC-1", TaskStatus.IN_PROGRESS, AgentReport.QUESTION, "keep v2?");

    job.run();

    verify(panel, times(2)).answer(anyString(), any(), anyString(), any(), anyBoolean());
  }

  @Nested
  class LeftToHuman {

    @Test
    void leavesQuestionForPermissionToTheHumanWhereTheMasterActs() {
      state.putTask(
          "ABC-1",
          askingTask()
              .withStatus(TaskStatus.DEPLOY_CONFLICT)
              .withMessage("edits in the deploy worktree denied")
              .withReport(AgentReport.PERMISSION)
              .build());

      job.run();

      verify(panel, never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
    }

    @Test
    void leavesQuestionWithNoTextToTheHumanRatherThanRetryingIt() {
      state.putTask(
          "ABC-1", askingTask().withStatus(TaskStatus.REVIEW_PENDING).withMessage(null).build());

      job.run();

      TaskState left = state.task("ABC-1").orElseThrow();
      assertThat(left.work().arbiterOrNone().unanswered()).isEqualTo(left.standing().askedDigest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ship", "plan"})
    void leavesQuestionOnPlanToThePlanReviewWhateverTheMasterKeeps(String kept) {
      state.putTask(
          "ABC-1",
          askingTask()
              .withStatus(TaskStatus.PLAN_PENDING)
              .withMessage("plan revised, approve?")
              .build());
      when(config.load()).thenReturn(masterAnswerJob().withMine(List.of(kept)).config());

      job.run();

      verify(panel, never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
    }

    @Test
    void keepsPlanQuestionWithTheMasterWhileThePlanReviewReadsIt() {
      state.putTask(
          "ABC-1",
          askingTask()
              .withStatus(TaskStatus.PLAN_PENDING)
              .withMessage("plan revised, approve?")
              .build());

      job.run();

      assertThat(state.task("ABC-1").orElseThrow().work().arbiterOrNone().unanswered()).isEmpty();
    }

    @Test
    void leavesPlanApprovalToTheHumanWhereTheMasterDoesNotHoldThePlan() {
      state.putTask(
          "ABC-1",
          askingTask()
              .withPlanGate(PlanGate.CLOSED)
              .withMessage("the plan is written, may I start?")
              .build());
      when(config.load()).thenReturn(masterAnswerJob().withMine(List.of("plan")).config());

      job.run();

      verify(panel, never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
    }

    @Test
    void leavesTheQuestionToTheHumanWhoKeptAnswering() {
      TaskState asking = askingTask().build();
      state.putTask("ABC-1", asking);
      when(config.load()).thenReturn(masterAnswerJob().withMine(List.of("answer")).config());

      job.run();

      verify(panel, never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
    }

    @ParameterizedTest
    @EnumSource(TaskStop.Trigger.class)
    void leavesTheQuestionOfTaskJagtStoppedToTheHuman(TaskStop.Trigger trigger) {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.message("keep v2?").report(AgentReport.QUESTION))
              .work(wb -> wb.stop(new TaskStop(trigger, 1L, "the evidence")))
              .build());

      job.run();

      verify(panel, never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
    }

    @Test
    void stopsRunawayLoopAtTheNinthAnswerOverAnUnchangedTree() {
      TaskState asking =
          askingTask()
              .withStatus(TaskStatus.REVIEW_PENDING)
              .withMessage("override the gate?")
              .build();
      state.putTask("ABC-1", asking);
      when(answers.answersOverThisTree(asking)).thenReturn(9);

      job.run();

      verify(panel, never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
      assertThat(state.task("ABC-1").orElseThrow().work().arbiterOrNone().unanswered())
          .isEqualTo(TurnMarks.asked(asking));
    }

    @Test
    void leavesRepositoryRequestToTheHumanWhoKeptTheRight() {
      state.putTask(
          "ABC-1",
          askingTask().withMessage("needs the registry").withRepoRequest("registry").build());
      when(config.load()).thenReturn(masterAnswerJob().withMine(List.of("repo")).config());

      job.run();

      verify(panel, never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
    }
  }
}
