package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestPollingTaskBuilder.pollingTask;
import static dev.jagt.orchestrator.job.review.TestAutoReviewSchedulerBuilder.autoReviewScheduler;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.AutoReviewConfig;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.nio.file.Path;
import java.time.Duration;
import lombok.Getter;

@Getter
public final class FakeAutoReviewWorld {

  private final long now = new FakeClock().millis();
  private final TaskState due =
      pollingTask()
          .withMrCreatedAt(now - Duration.ofMinutes(30).toMillis())
          .withLastPolledAt(now - Duration.ofMinutes(30).toMillis())
          .build();
  private final TaskState windowElapsed =
      pollingTask().withMrCreatedAt(now - Duration.ofHours(25).toMillis()).build();
  private final TaskState closedOther =
      pollingTask()
          .withStatus(TaskStatus.DONE)
          .withMrUrl("http://mr/2")
          .withMrCreatedAt(now - Duration.ofMinutes(30).toMillis())
          .build();
  private final ReviewSweepService sweep = mock(ReviewSweepService.class);
  private final ConfigService config = mock(ConfigService.class);
  private final FakeJobFaults faults = new FakeJobFaults();
  private final StateService state;
  private final AutoReviewScheduler scheduler;

  public FakeAutoReviewWorld(Path root) {
    state = stateService().withRoot(root).build();
    when(config.load())
        .thenReturn(
            ConfigFile.defaults().withAutoReview(AutoReviewConfig.defaults().withEnabled(true)));
    when(sweep.sweep(any()))
        .thenReturn(
            new ReviewSweepService.SweepResult(
                ReviewSweepService.SweepResult.Kind.PENDING, "pending"));
    scheduler =
        autoReviewScheduler()
            .withRoot(root)
            .build(state, config, sweep, Runnable::run, new FakeClock(), faults);
  }
}
