package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestPollingTaskBuilder.pollingTask;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.review.AutoReviewCadence;
import dev.jagt.orchestrator.task.TaskState;
import java.time.Duration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AutoReviewSchedulerDecisionTest {

  private static final AutoReviewCadence CADENCE =
      new AutoReviewCadence(true, Duration.ofHours(24), 10, 60, 240);
  private static final long NOW = 1_000_000_000_000L;

  @ParameterizedTest
  @CsvSource(
      nullValues = "null",
      value = {
        "http://mr/1, true, 999998800000, 999998800000, POLL",
        "http://mr/1, true, 999998800000, 999999880000, SKIP",
        "http://mr/1, true, 999910000000, 0, WINDOW_ELAPSED",
        "http://mr/1, false, 999998800000, 0, SKIP",
        "null, true, 999998800000, 0, SKIP",
        "http://mr/1, true, 1000000000000, 999999400000, POLL"
      })
  void decidesFromTheOptInTheRequestAndTheRoundsClocks(
      String mrUrl,
      boolean autoReview,
      long mrCreatedAt,
      long lastPolledAt,
      AutoReviewScheduler.Action expected) {
    TaskState task =
        pollingTask()
            .withMrUrl(mrUrl)
            .withAutoReview(autoReview)
            .withMrCreatedAt(mrCreatedAt)
            .withLastPolledAt(lastPolledAt)
            .build();

    assertThat(AutoReviewScheduler.decide(task, CADENCE, NOW)).isEqualTo(expected);
  }
}
