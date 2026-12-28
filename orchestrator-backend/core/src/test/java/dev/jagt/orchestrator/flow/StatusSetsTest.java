package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskStatus;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class StatusSetsTest {

  @ParameterizedTest
  @CsvSource({
    "REVIEW_PENDING, true",
    "CI_POLLING, true",
    "IN_PROGRESS, false",
    "CI_FAILED, false",
    "DEPLOYED, false"
  })
  void aTaskHasLeftTheSessionOnlyWhereReviewOrTheHostHoldsIt(TaskStatus status, boolean left) {
    assertThat(StatusSets.leftTheSession(status)).isEqualTo(left);
  }
}
