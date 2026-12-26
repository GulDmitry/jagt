package dev.jagt.orchestrator.job.codereview;

import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestState;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import lombok.With;

@With
public record TestChangeAnswerBuilder(String diff, RequestState state) {

  public static TestChangeAnswerBuilder changeAnswer() {
    return new TestChangeAnswerBuilder("", RequestState.OPEN);
  }

  public Billed<RequestChange> failed() {
    return new Billed<>(
        new Reading.Unreadable<>(Observation.Cause.FAILED), TokenUsage.NONE, "the host refused", 0);
  }

  public Billed<RequestChange> build() {
    return Billed.read(
        RequestChange.defaults().withHeadSha("e").withDiff(diff).withState(state), TokenUsage.NONE);
  }
}
