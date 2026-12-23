package dev.jagt.orchestrator.task;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.deploy.Checks;
import org.junit.jupiter.api.Test;

class TaskStatePipelineUrlTest {

  @Test
  void listedPipelineUrlIsKept() {
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build();

    assertThat(
            task.withChecks(c -> c.withPipelineUrl("https://host/pipelines/9"))
                .checks()
                .pipelineUrl())
        .isEqualTo("https://host/pipelines/9");
  }

  @Test
  void readThatListedNoneKeepsTheOneAnEarlierReadListed() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .build()
            .withChecks(c -> c.toBuilder().pipelineUrl("https://host/pipelines/9").build());

    assertThat(task.withChecks(c -> c.withPipelineUrl(" ")).checks().pipelineUrl())
        .isEqualTo("https://host/pipelines/9");
  }

  @Test
  void resettingTheChecksForgetsThePipelineUrl() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .build()
            .withChecks(c -> c.toBuilder().pipelineUrl("https://host/pipelines/9").build());

    assertThat(task.withChecks(Checks::withChecksReset).checks().pipelineUrl()).isNull();
  }
}
