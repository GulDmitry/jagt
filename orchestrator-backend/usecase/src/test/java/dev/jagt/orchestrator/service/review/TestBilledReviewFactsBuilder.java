package dev.jagt.orchestrator.service.review;

import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;

public record TestBilledReviewFactsBuilder() {

  public static TestBilledReviewFactsBuilder billedReviewFacts() {
    return new TestBilledReviewFactsBuilder();
  }

  public Billed<ReviewFacts> build() {
    return Billed.read(
        new ReviewFacts(
            new ReviewFacts.Request(true, false, false, false, 7),
            new ReviewFacts.Pipeline("success", "", ""),
            new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0)),
        TokenUsage.NONE);
  }
}
