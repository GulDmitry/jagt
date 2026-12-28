package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.usage.TokenUsage;

/** A paid read that could not be read, naming the sentence its source gave. */
public record TestUnreadBuilder(String failure) {

  public static TestUnreadBuilder unread() {
    return new TestUnreadBuilder("the host refused");
  }

  public TestUnreadBuilder withFailure(String failure) {
    return new TestUnreadBuilder(failure);
  }

  public <T> Billed<T> build() {
    return new Billed<>(
        new Reading.Unreadable<>(Observation.Cause.FAILED), TokenUsage.NONE, failure, 0);
  }
}
