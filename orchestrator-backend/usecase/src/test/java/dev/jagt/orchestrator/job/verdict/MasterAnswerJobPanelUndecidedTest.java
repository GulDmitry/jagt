package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.TestMasterAnswerTaskBuilder.askingTask;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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

  private FakeMasterAnswerJobWorld world;

  @BeforeEach
  void panelUndecided() {
    world = new FakeMasterAnswerJobWorld(root);
    when(world.getPanel().answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelUndecided("the read returned no findings"));
  }

  @Test
  void answersQuestionWhereTheMasterLeftAnEarlierStepToTheHuman() {
    TaskState asking = askingTask().build();
    world
        .getState()
        .putTask(
            "ABC-1",
            asking.withWork(
                w -> w.withMaster(Master.defaults().withLeft("deploy src/Login.java"))));

    world.getJob().run();

    verify(world.getPanel())
        .answer(eq("ABC-1"), any(), eq(asking.standing().message()), any(), anyBoolean());
  }

  @Test
  void answersQuestionOnTaskWhoseDeployItPressedAndWasRefused() {
    TaskState asking = askingTask().withStatus(TaskStatus.APPROVED).withLastActiveAt(7).build();
    world
        .getState()
        .putTask(
            "ABC-1", asking.withWork(w -> w.withMaster(Master.defaults().withPressedDeploy("7"))));

    world.getJob().run();

    verify(world.getPanel())
        .answer(eq("ABC-1"), any(), eq(asking.standing().message()), any(), anyBoolean());
  }

  @Test
  void answersQuestionThatCameAfterItSealedItsReadOfTheRound() {
    TaskState asking = askingTask().withStatus(TaskStatus.REVIEW_PENDING).build();
    world
        .getState()
        .putTask(
            "ABC-1",
            asking.withWork(w -> w.withMaster(Master.defaults().withSeal("fingerprint", 0))));

    world.getJob().run();

    verify(world.getPanel())
        .answer(eq("ABC-1"), any(), eq(asking.standing().message()), any(), anyBoolean());
  }
}
