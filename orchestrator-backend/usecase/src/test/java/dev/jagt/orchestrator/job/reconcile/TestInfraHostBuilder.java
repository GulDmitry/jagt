package dev.jagt.orchestrator.job.reconcile;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;

public record TestInfraHostBuilder(String pipelineUrl) {

  public static TestInfraHostBuilder infraHost() {
    return new TestInfraHostBuilder("https://host.invalid/p/1");
  }

  public Reading<List<FailedJob>> infraFailure() {
    return new Reading.Read<>(
        List.of(new FailedJob("1", "unit-tests", "runner_system_failure", true)));
  }

  public Answer<String> pendingRetry() {
    return new Answer<>(Optional.of("pending"), TokenUsage.NONE);
  }
}
