package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.TestMasterAnswerTaskBuilder.askingTask;
import static dev.jagt.orchestrator.job.verdict.TestMasterAnswerJobBuilder.masterAnswerJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.PanelAnswer;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class MasterAnswerJobLeftToHumanTest {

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
