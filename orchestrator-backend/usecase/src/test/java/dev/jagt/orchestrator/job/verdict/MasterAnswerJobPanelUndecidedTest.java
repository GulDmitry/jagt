package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.TestFlowReportsBuilder.flowReports;
import static dev.jagt.orchestrator.job.TestMasterAnswerTaskBuilder.askingTask;
import static dev.jagt.orchestrator.job.verdict.TestMasterAnswerJobBuilder.masterAnswerJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.FlowReports;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.PanelAnswer;
import dev.jagt.orchestrator.service.master.PanelUndecided;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterAnswerJobPanelUndecidedTest {

  @TempDir private Path root;

  private PanelAnswer panel;
  private MasterAnswers answers;
  private StateService state;
  private MasterAnswerJob job;

  @BeforeEach
  void panelUndecided() {
    ConfigService config = mock(ConfigService.class);
    when(config.load()).thenReturn(masterAnswerJob().config());
    panel = mock(PanelAnswer.class);
    answers = mock(MasterAnswers.class);
    state = stateService().withRoot(root).build();
    job = masterAnswerJob().build(state, config, panel, answers);
    when(panel.answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelUndecided("the read returned no findings"));
  }

  @Test
  void answersQuestionWhereTheMasterLeftAnEarlierStepToTheHuman() {
    TaskState asking = askingTask().build();
    state.putTask(
        "ABC-1",
        asking.withWork(w -> w.withMaster(Master.defaults().withLeft("deploy src/Login.java"))));

    job.run();

    verify(panel).answer(eq("ABC-1"), any(), eq(asking.standing().message()), any(), anyBoolean());
  }

  @Test
  void answersQuestionOnTaskWhoseDeployItPressedAndWasRefused() {
    TaskState asking = askingTask().withStatus(TaskStatus.APPROVED).withLastActiveAt(7).build();
    state.putTask(
        "ABC-1", asking.withWork(w -> w.withMaster(Master.defaults().withPressedDeploy("7"))));

    job.run();

    verify(panel).answer(eq("ABC-1"), any(), eq(asking.standing().message()), any(), anyBoolean());
  }

  @Test
  void answersQuestionThatCameAfterItSealedItsReadOfTheRound() {
    TaskState asking = askingTask().withStatus(TaskStatus.REVIEW_PENDING).build();
    state.putTask(
        "ABC-1", asking.withWork(w -> w.withMaster(Master.defaults().withSeal("fingerprint", 0))));

    job.run();

    verify(panel).answer(eq("ABC-1"), any(), eq(asking.standing().message()), any(), anyBoolean());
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
}
