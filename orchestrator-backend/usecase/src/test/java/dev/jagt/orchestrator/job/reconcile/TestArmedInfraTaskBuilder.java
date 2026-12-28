package dev.jagt.orchestrator.job.reconcile;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import java.util.List;
import lombok.With;

@With
public record TestArmedInfraTaskBuilder(String pipelineStatus, boolean sent) {

  public static TestArmedInfraTaskBuilder armedTask() {
    return new TestArmedInfraTaskBuilder("failed", false);
  }

  public TaskState build() {
    InfraRetry retry =
        new InfraRetry(
            1_000,
            "shop",
            "https://host.invalid/p/1",
            "unit-tests",
            "runner_system_failure",
            sent,
            1,
            2);
    return TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
        .build()
        .withChecks(
            c -> c.toBuilder().pipelineStatus(pipelineStatus).infraRetries(List.of(retry)).build());
  }
}
