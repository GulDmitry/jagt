package dev.jagt.orchestrator.job.verdict;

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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.PanelAnswer;
import dev.jagt.orchestrator.service.master.PanelDecision;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class MasterAnswerJobBeforeThePlanTest {

  @TempDir private Path root;

  private StateService state;
  private PanelAnswer panel;
  private ConfigService config;
  private MasterAnswerJob job;

  @BeforeEach
  void setUp() throws Exception {
    state = stateService().withRoot(root).build();
    panel = mock(PanelAnswer.class);
    config = mock(ConfigService.class);
    when(config.load()).thenReturn(masterAnswerJob().withMine(List.of("plan")).config());
    MasterAnswers answers = mock(MasterAnswers.class);
    job = masterAnswerJob().build(state, config, panel, answers);
  }

  @Test
  void leavesPlanApprovalToTheHumanWhereTheMasterDoesNotHoldThePlan() {
    state.putTask(
        "ABC-1",
        askingTask()
            .withStatus(TaskStatus.PLAN_PENDING)
            .withPlanGate(PlanGate.CLOSED)
            .withMessage("the plan is written, may I start?")
            .build());

    job.run();

    verify(panel, never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
  }

  @ParameterizedTest
  @EnumSource(
      value = PlanGate.class,
      names = {"CLOSED", "REQUIRED"})
  void leavesScopeQuestionToTheHumanWhoKeptScope(PlanGate gate) {
    state.putTask(
        "ABC-1",
        askingTask()
            .withStatus(TaskStatus.IN_PROGRESS)
            .withPlanGate(gate)
            .withMessage("the ticket leaves the retry count open, which one?")
            .build());
    when(config.load()).thenReturn(masterAnswerJob().withMine(List.of("scope")).config());

    job.run();

    verify(panel, never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
  }

  @Test
  void answersScopeQuestionWherePlanIsMineAndScopeIsNotAndKeepsTheGateClosed() {
    when(panel.answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelDecision("keep v2 beside v3", "", Press.NONE));
    TaskState asking =
        askingTask()
            .withStatus(TaskStatus.IN_PROGRESS)
            .withPlanGate(PlanGate.CLOSED)
            .withMessage("which retry count?")
            .build();
    state.putTask("ABC-1", asking);

    job.run();

    verify(panel).answer(eq("ABC-1"), any(), eq("which retry count?"), any(), anyBoolean());
    assertThat(state.task("ABC-1").orElseThrow().gate().planGate()).isEqualTo(PlanGate.CLOSED);
  }
}
