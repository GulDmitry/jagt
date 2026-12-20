package dev.jagt.orchestrator.job.reconcile;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;

public record TestInfraHostBuilder(String pipelineUrl) {

  public static TestInfraHostBuilder infraHost() {
    return new TestInfraHostBuilder("https://host.invalid/p/1");
  }

  public Answer<List<FailedJob>> infraFailure() {
    return new Answer<>(
        Optional.of(List.of(new FailedJob("1", "unit-tests", "runner_system_failure", true))),
        TokenUsage.NONE);
  }

  public Answer<String> pendingRetry() {
    return new Answer<>(Optional.of("pending"), TokenUsage.NONE);
  }
}
