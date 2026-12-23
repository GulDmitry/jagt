package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;
import lombok.With;

@With
public record TestReviewFactsAnswerBuilder(boolean approved, boolean merged) {

  public static TestReviewFactsAnswerBuilder reviewFactsAnswer() {
    return new TestReviewFactsAnswerBuilder(false, false);
  }

  public Answer<ReviewFacts> build() {
    return new Answer<>(
        Optional.of(
            new ReviewFacts(
                new ReviewFacts.Request(true, approved, merged, false, 0),
                new ReviewFacts.Pipeline("success", "", ""),
                new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0))),
        TokenUsage.NONE);
  }
}
