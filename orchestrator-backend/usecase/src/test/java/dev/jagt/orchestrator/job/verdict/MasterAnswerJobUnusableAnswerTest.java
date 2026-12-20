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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.PanelAnswer;
import dev.jagt.orchestrator.service.master.PanelDecision;
import dev.jagt.orchestrator.service.master.PanelRefused;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskState;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterAnswerJobUnusableAnswerTest {

  @TempDir private Path root;

  private StateService state;
  private PanelAnswer panel;
  private MasterAnswers answers;
  private MasterAnswerJob job;

  @BeforeEach
  void setUp() throws Exception {
    state = stateService().withRoot(root).build();
    panel = mock(PanelAnswer.class);
    answers = mock(MasterAnswers.class);
    ConfigService config = mock(ConfigService.class);
    when(config.load()).thenReturn(masterAnswerJob().config());
    job = masterAnswerJob().build(state, config, panel, answers);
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
}
