package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.TestMasterAnswerTaskBuilder.askingTask;
import static dev.jagt.orchestrator.job.verdict.TestMasterAnswerJobBuilder.masterAnswerJob;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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

  private FakeMasterAnswerJobWorld world;

  @BeforeEach
  void setUp() throws Exception {
    world = new FakeMasterAnswerJobWorld(root);
  }

  @Test
  void leavesQuestionForPermissionToTheHumanWhereTheMasterActs() {
    world
        .getState()
        .putTask(
            "ABC-1",
            askingTask()
                .withStatus(TaskStatus.DEPLOY_CONFLICT)
                .withMessage("edits in the deploy worktree denied")
                .withReport(AgentReport.PERMISSION)
                .build());

    world.getJob().run();

    verify(world.getPanel(), never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
  }

  @Test
  void leavesQuestionWithNoTextToTheHumanRatherThanRetryingIt() {
    world
        .getState()
        .putTask(
            "ABC-1", askingTask().withStatus(TaskStatus.REVIEW_PENDING).withMessage(null).build());

    world.getJob().run();

    TaskState left = world.getState().task("ABC-1").orElseThrow();
    assertThat(left.work().arbiterOrNone().unanswered()).isEqualTo(left.standing().askedDigest());
  }

  @ParameterizedTest
  @ValueSource(strings = {"ship", "plan"})
  void leavesQuestionOnPlanToThePlanReviewWhateverTheMasterKeeps(String kept) {
    world
        .getState()
        .putTask(
            "ABC-1",
            askingTask()
                .withStatus(TaskStatus.PLAN_PENDING)
                .withMessage("plan revised, approve?")
                .build());
    when(world.getConfig().load()).thenReturn(masterAnswerJob().withMine(List.of(kept)).config());

    world.getJob().run();

    verify(world.getPanel(), never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
  }

  @Test
  void leavesPlanApprovalToTheHumanWhereTheMasterDoesNotHoldThePlan() {
    world
        .getState()
        .putTask(
            "ABC-1",
            askingTask()
                .withPlanGate(PlanGate.CLOSED)
                .withMessage("the plan is written, may I start?")
                .build());
    when(world.getConfig().load()).thenReturn(masterAnswerJob().withMine(List.of("plan")).config());

    world.getJob().run();

    verify(world.getPanel(), never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
  }

  @Test
  void leavesTheQuestionToTheHumanWhoKeptAnswering() {
    TaskState asking = askingTask().build();
    world.getState().putTask("ABC-1", asking);
    when(world.getConfig().load())
        .thenReturn(masterAnswerJob().withMine(List.of("answer")).config());

    world.getJob().run();

    verify(world.getPanel(), never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
  }

  @ParameterizedTest
  @EnumSource(TaskStop.Trigger.class)
  void leavesTheQuestionOfTaskJagtStoppedToTheHuman(TaskStop.Trigger trigger) {
    world
        .getState()
        .putTask(
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
                .standing(sb -> sb.message("keep v2?").report(AgentReport.QUESTION))
                .work(wb -> wb.stop(new TaskStop(trigger, 1L, "the evidence")))
                .build());

    world.getJob().run();

    verify(world.getPanel(), never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
  }

  @Test
  void stopsRunawayLoopAtTheNinthAnswerOverAnUnchangedTree() {
    TaskState asking =
        askingTask()
            .withStatus(TaskStatus.REVIEW_PENDING)
            .withMessage("override the gate?")
            .build();
    world.getState().putTask("ABC-1", asking);
    when(world.getAnswers().answersOverThisTree(asking)).thenReturn(9);

    world.getJob().run();

    verify(world.getPanel(), never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
    assertThat(world.unansweredOf("ABC-1")).isEqualTo(TurnMarks.asked(asking));
  }

  @Test
  void leavesRepositoryRequestToTheHumanWhoKeptTheRight() {
    world
        .getState()
        .putTask(
            "ABC-1",
            askingTask().withMessage("needs the registry").withRepoRequest("registry").build());
    when(world.getConfig().load()).thenReturn(masterAnswerJob().withMine(List.of("repo")).config());

    world.getJob().run();

    verify(world.getPanel(), never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
  }
}
