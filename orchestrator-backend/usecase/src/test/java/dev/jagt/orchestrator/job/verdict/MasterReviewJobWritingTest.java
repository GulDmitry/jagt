package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.master.TestMasterReviewBuilder.bareMasterReview;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.review.ArbiterConfig;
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
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterReviewJobWritingTest {

  @TempDir private Path root;

  private MasterRuling verdicts;
  private MasterReviewJob job;

  @BeforeEach
  void theRoundIsOnTheBoard() {
    ConfigService config = mock(ConfigService.class);
    verdicts = mock(MasterRuling.class);
    StateService state = stateService().withRoot(root).build();
    MasterReview reviews = new MasterReview(new ReviewSeal(state));
    job = new MasterReviewJob(state, config, mock(MasterPanel.class), reviews, verdicts);
    TaskState back =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
            .build()
            .withWork(
                w -> w.withTurn(new Turn("round-not-ready", 5, "", 5_000, Map.of(), List.of())));
    state.putTask("ABC-1", back);
    reviews.write("ABC-1", back, bareMasterReview().withRound(5).build(), "");
    when(config.load())
        .thenReturn(
            ConfigFile.defaults().withArbiter(new ArbiterConfig("act", null, null, null, null)));
  }

  @Test
  @Tag("scenario:unattended-work/a-task-moved-on-while-a-job-read-it")
  void endsGoneWhereTheVerdictsRecordsWereDroppedForTheWorktreeDoneRemoved() {
    when(verdicts.act(anyString(), any(), any(), any()))
        .thenReturn(Acted.moved().and(new Writing.Gone("/removed")));

    JobOutcome outcome = job.run();

    assertThat(outcome).isEqualTo(JobOutcome.gone("/removed"));
  }

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void endsFaultedWhereTheVerdictsRecordsCouldNotBeWritten() {
    when(verdicts.act(anyString(), any(), any(), any()))
        .thenReturn(Acted.moved().and(new Writing.Unwritten("disk full")));

    JobOutcome outcome = job.run();

    assertThat(outcome).isEqualTo(JobOutcome.faulted("disk full"));
  }
}
