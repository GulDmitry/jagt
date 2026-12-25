package dev.jagt.orchestrator.service.round;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.util.List;
import org.junit.jupiter.api.Test;

class RoundMergingTest {

  private final ReviewFacts.Request open = new ReviewFacts.Request(true, false, false, false, 5);
  private final ReviewFacts.Pipeline green = new ReviewFacts.Pipeline("success", "", "");

  @Test
  void sumsTheThreadsEachRepositoryLeftOutOfItsRead() {
    ReviewFacts api =
        new ReviewFacts(
            open, green, new ReviewFacts.Discussion(List.of("api: a"), List.of(), List.of(), 153));
    ReviewFacts web =
        new ReviewFacts(
            open, green, new ReviewFacts.Discussion(List.of("web: b"), List.of(), List.of(), 7));

    ReviewFacts merged = RoundMerging.merged(List.of(api, web));

    assertThat(merged.discussion().omitted()).isEqualTo(160);
    assertThat(merged.discussion().threads()).containsExactly("api: a", "web: b");
  }
}
