package dev.jagt.orchestrator.flow.deploy;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import java.util.List;
import org.junit.jupiter.api.Test;

class InfraPhaseTest {

  @Test
  void isSpentOnceTheLastRetryOfTheBudgetWasSent() {
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.CI_POLLING)
            .build()
            .withInfraRetries(
                List.of(
                    new InfraRetry(
                        1_000,
                        "shop",
                        "https://host.invalid/p/1",
                        "unit-tests",
                        "runner_system_failure",
                        true,
                        3,
                        3)));

    assertThat(InfraPhase.of(task)).isEqualTo(InfraPhase.SPENT);
  }
}
