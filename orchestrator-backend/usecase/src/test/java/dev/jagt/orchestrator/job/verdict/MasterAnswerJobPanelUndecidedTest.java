package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.TestMasterAnswerTaskBuilder.askingTask;
import static dev.jagt.orchestrator.job.verdict.TestMasterAnswerJobBuilder.masterAnswerJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.PanelAnswer;
import dev.jagt.orchestrator.service.master.PanelUndecided;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterAnswerJobPanelUndecidedTest {

  @TempDir private Path root;

  private ConfigService config;
  private PanelAnswer panel;
  private MasterAnswers answers;
  private StateService state;
  private MasterAnswerJob job;

  @BeforeEach
  void panelUndecided() {
    config = mock(ConfigService.class);
    panel = mock(PanelAnswer.class);
    answers = mock(MasterAnswers.class);
    state = stateService().withRoot(root).build();
    when(config.load()).thenReturn(masterAnswerJob().config());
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
}
