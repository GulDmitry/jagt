package dev.jagt.orchestrator.job.codereview.signals;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.job.codereview.request.ReviewLedger;
import dev.jagt.orchestrator.job.codereview.request.ReviewSubjects;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import org.junit.jupiter.api.Test;

class ReviewSignalsJobNameTest {

  private final ReviewSignalsJob job =
      new ReviewSignalsJob(
          mock(ReviewLedger.class),
          mock(ReviewSubjects.class),
          mock(RequestNotes.class),
          mock(SignalRecorder.class));

  @Test
  void theJobIsKnownByItsConfigKey() {
    assertThat(job.id()).isEqualTo("review-signals");
  }

  @Test
  void theJobIsDescribedOnTheBoard() {
    assertThat(job.describe()).isNotBlank();
  }
}
