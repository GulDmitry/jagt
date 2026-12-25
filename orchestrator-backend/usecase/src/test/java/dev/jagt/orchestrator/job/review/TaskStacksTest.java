package dev.jagt.orchestrator.job.review;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.FakeWorktreeContainers;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class TaskStacksTest {

  private final FakeWorktreeContainers containers = new FakeWorktreeContainers();

  @Test
  void suspendsTheWorktreeOfTheTasksRepository() {
    new TaskStacks(containers)
        .suspend(TaskStateBuilder.of("shop", "/wt/shop", TaskStatus.VERIFYING).build());

    assertThat(containers.recorded().suspended()).containsExactly(Path.of("/wt/shop"));
  }

  @Test
  void suspendsNothingForTaskWithoutWorktree() {
    new TaskStacks(containers)
        .suspend(TaskStateBuilder.of("shop", null, TaskStatus.VERIFYING).build());

    assertThat(containers.recorded().suspended()).isEmpty();
  }
}
