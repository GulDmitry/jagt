package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterPanel;
import dev.jagt.orchestrator.service.master.MasterReview;
import dev.jagt.orchestrator.service.master.ReviewSeal;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MasterReviewJobTest {

  @TempDir private Path root;

  private ConfigService config;
  private MasterPanel panel;
  private StateService state;
  private MasterReviewJob job;

  @BeforeEach
  void masterReviewJobOverStateOnDisk() {
    config = mock(ConfigService.class);
    panel = mock(MasterPanel.class);
    MasterRuling verdicts = mock(MasterRuling.class);
    state = stateService().withRoot(root).build();
    MasterReview reviews = new MasterReview(new ReviewSeal(state));
    job = new MasterReviewJob(state, config, panel, reviews, verdicts);
  }

  @Test
  void readsNoRoundWhileTheMasterIsOff() {
    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build());
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ConfigFile.ArbiterConfig("off", null, null, null, null)));

    job.run();

    verify(panel, never()).review(anyString(), any(), any());
  }

  @ParameterizedTest
  @CsvSource({"false,1", "true,0"})
  void handsRoundThatCameBackAndNobodyJudgedToTheMastersPanelOnceItsReviewBeforeTheShipHasRead(
      boolean preShipPending, int asked) {
    TaskState back =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
            .standing(sb -> sb.lastActiveAt(2_000L))
            .build();
    state.putTask("ABC-1", back);
    ConfigFile.ArbiterConfig master = new ConfigFile.ArbiterConfig("judge", null, null, null, null);
    when(config.load()).thenReturn(ConfigFile.defaults().withArbiter(master));
    when(panel.preShipPending("ABC-1")).thenReturn(preShipPending);

    job.run();

    verify(panel, times(asked)).review("ABC-1", back, master);
  }

  @Test
  void handsPlanToThePlanReadingPanelNotTheRoundReadingOne() {
    TaskState planned =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING).build();
    state.putTask("ABC-1", planned);
    ConfigFile.ArbiterConfig master = new ConfigFile.ArbiterConfig("judge", null, null, null, null);
    when(config.load()).thenReturn(ConfigFile.defaults().withArbiter(master));

    job.run();

    verify(panel).plan("ABC-1", planned, master);
    verify(panel, never()).review(anyString(), any(), any());
  }

  @Test
  void asksNothingAgainOfPlanWhoseQuestionWasAskedOverTheSameInputs() {
    TaskState planned =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING).build();
    state.putTask("ABC-1", planned);
    ConfigFile.ArbiterConfig master = new ConfigFile.ArbiterConfig("act", null, null, null, null);
    when(config.load()).thenReturn(ConfigFile.defaults().withArbiter(master));
    when(panel.planAsked("ABC-1", planned)).thenReturn(true);

    job.run();

    verify(panel, never()).plan(anyString(), any(), any());
  }

  @Test
  void readsNothingOfTaskTheSessionStillWorksOn() {
    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ConfigFile.ArbiterConfig("judge", null, null, null, null)));

    job.run();

    verify(panel, never()).review(anyString(), any(), any());
    verify(panel, never()).plan(anyString(), any(), any());
  }
}
