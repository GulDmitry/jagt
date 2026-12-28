package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterPanel;
import dev.jagt.orchestrator.service.master.MasterReview;
import dev.jagt.orchestrator.service.master.ReviewSeal;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Writing;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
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
  private ConfigFile.ArbiterConfig master;
  private TaskState back;
  private TaskState planned;

  @BeforeEach
  void masterReviewJobOverStateOnDisk() {
    config = mock(ConfigService.class);
    panel = mock(MasterPanel.class);
    MasterRuling verdicts = mock(MasterRuling.class);
    state = stateService().withRoot(root).build();
    MasterReview reviews = new MasterReview(new ReviewSeal(state));
    job = new MasterReviewJob(state, config, panel, reviews, verdicts);
    master = new ConfigFile.ArbiterConfig("judge", null, null, List.of(), null);
    when(config.load()).thenReturn(ConfigFile.defaults().withArbiter(master));
    back =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
            .standing(sb -> sb.lastActiveAt(2_000L))
            .build();
    planned = TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING).build();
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
    state.putTask("ABC-1", back);
    when(panel.preShipPending("ABC-1")).thenReturn(preShipPending);

    job.run();

    verify(panel, times(asked)).review("ABC-1", back, master);
  }

  @Test
  @Tag("scenario:unattended-work/a-task-moved-on-while-a-job-read-it")
  void endsGoneWhereThePanelFoundTheWorktreeRemoved() {
    state.putTask("ABC-1", back);
    when(panel.review("ABC-1", back, master)).thenReturn(new Writing.Gone("/removed"));

    JobOutcome outcome = job.run();

    assertThat(outcome).isEqualTo(JobOutcome.gone("/removed"));
  }

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void endsFaultedWhereThePanelCouldNotWriteTheReviewFile() {
    state.putTask("ABC-1", back);
    when(panel.review("ABC-1", back, master)).thenReturn(new Writing.Unwritten("disk full"));

    JobOutcome outcome = job.run();

    assertThat(outcome).isEqualTo(JobOutcome.faulted("disk full"));
  }

  @Test
  void endsRanWhereThePanelWroteThePlanReview() {
    state.putTask("ABC-1", planned);
    when(panel.plan("ABC-1", planned, master)).thenReturn(new Writing.Written());

    JobOutcome outcome = job.run();

    assertThat(outcome).isEqualTo(JobOutcome.ran());
  }

  @Test
  void handsPlanToThePlanReadingPanelNotTheRoundReadingOne() {
    state.putTask("ABC-1", planned);

    job.run();

    verify(panel).plan("ABC-1", planned, master);
    verify(panel, never()).review(anyString(), any(), any());
  }

  @Test
  void asksNothingAgainOfPlanWhoseQuestionWasAskedOverTheSameInputs() {
    state.putTask("ABC-1", planned);
    ConfigFile.ArbiterConfig acting =
        new ConfigFile.ArbiterConfig(
            "act", null, null, List.of("scope", "plan", "replan", "deploy", "revert"), null);
    when(config.load()).thenReturn(ConfigFile.defaults().withArbiter(acting));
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
                .withArbiter(new ConfigFile.ArbiterConfig("judge", null, null, List.of(), null)));

    job.run();

    verify(panel, never()).review(anyString(), any(), any());
    verify(panel, never()).plan(anyString(), any(), any());
  }
}
