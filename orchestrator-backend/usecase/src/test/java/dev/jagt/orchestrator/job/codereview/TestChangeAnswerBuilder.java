package dev.jagt.orchestrator.job.codereview;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestState;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.Optional;
import lombok.With;

@With
public record TestChangeAnswerBuilder(String diff, RequestState state) {

  public static TestChangeAnswerBuilder changeAnswer() {
    return new TestChangeAnswerBuilder("", RequestState.OPEN);
  }

  public Answer<RequestChange> failed() {
    return Answer.failed(TokenUsage.NONE, "the host refused");
  }

  public Answer<RequestChange> build() {
    return new Answer<>(
        Optional.of(RequestChange.defaults().withHeadSha("e").withDiff(diff).withState(state)),
        TokenUsage.NONE);
  }
}
