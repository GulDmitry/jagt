package dev.jagt.orchestrator.job.conflict;

import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import lombok.With;

@With
public record TestRequestAnswerBuilder(boolean closed) {

  public static TestRequestAnswerBuilder requestAnswer() {
    return new TestRequestAnswerBuilder(true);
  }

  public Billed<ReviewFacts> build() {
    return Billed.read(
        new ReviewFacts(
            new ReviewFacts.Request(true, false, false, closed, 0),
            new ReviewFacts.Pipeline("none", "", ""),
            new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0)),
        TokenUsage.NONE);
  }
}
