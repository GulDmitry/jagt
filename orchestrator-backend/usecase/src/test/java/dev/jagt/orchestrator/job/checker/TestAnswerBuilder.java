package dev.jagt.orchestrator.job.checker;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.Optional;

public record TestAnswerBuilder() {

  public static TestAnswerBuilder answer() {
    return new TestAnswerBuilder();
  }

  public <T> Answer<T> of(T fact) {
    return new Answer<>(Optional.of(fact), TokenUsage.NONE);
  }

  public <T> Answer<T> empty() {
    return new Answer<>(Optional.empty(), TokenUsage.NONE);
  }
}
