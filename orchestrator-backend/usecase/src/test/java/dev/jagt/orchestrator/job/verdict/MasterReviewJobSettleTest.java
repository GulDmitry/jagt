package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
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
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Writing;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterReviewJobSettleTest {

  @TempDir private Path root;

  private MasterReview reviews;
  private MasterReviewJob job;

  @BeforeEach
  void theRoundIsOnTheBoard() {
    ConfigService config = mock(ConfigService.class);
    StateService state = stateService().withRoot(root).build();
    reviews = mock(MasterReview.class);
    MasterPanel panel = mock(MasterPanel.class);
    when(panel.review(anyString(), any(), any())).thenReturn(new Writing.Written());
    job = new MasterReviewJob(state, config, panel, reviews, mock(MasterRuling.class));
    state.putTask(
        "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build());
    when(config.load())
        .thenReturn(
            ConfigFile.defaults().withArbiter(new ArbiterConfig("judge", null, null, null, null)));
  }

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void endsFaultedWhereTheSealCouldNotBeSettled() {
    when(reviews.settle(anyString(), any())).thenReturn(new Writing.Unwritten("disk full"));

    JobOutcome outcome = job.run();

    assertThat(outcome).isEqualTo(JobOutcome.faulted("disk full"));
  }

  @Test
  @Tag("scenario:unattended-work/a-task-moved-on-while-a-job-read-it")
  void endsGoneWhereTheTaskLeftTheStateBeforeTheSealWasSettled() {
    when(reviews.settle(anyString(), any())).thenReturn(new Writing.Gone("task ABC-1"));

    JobOutcome outcome = job.run();

    assertThat(outcome).isEqualTo(JobOutcome.gone("task ABC-1"));
  }
}
