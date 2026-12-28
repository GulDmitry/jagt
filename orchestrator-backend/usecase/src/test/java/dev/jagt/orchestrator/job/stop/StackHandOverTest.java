package dev.jagt.orchestrator.job.stop;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.job.review.TaskStacks;
import dev.jagt.orchestrator.port.StateEvents.StateWritten;
import dev.jagt.orchestrator.service.FakeWorktreeContainers;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StackHandOverTest {

  private final FakeWorktreeContainers containers = new FakeWorktreeContainers();
  private final StackHandOver handOver = new StackHandOver(new TaskStacks(containers));

  @Test
  void stopsStacksWhenTaskLeavesInProgressForReviewPending() {
    var before = TaskStateBuilder.of("shop", "/wt/shop", TaskStatus.IN_PROGRESS).build();
    var after = TaskStateBuilder.of("shop", "/wt/shop", TaskStatus.REVIEW_PENDING).build();

    handOver.observe(new StateWritten(Map.of("ABC-42", before), Map.of("ABC-42", after)));

    assertThat(containers.recorded().suspended()).containsExactly(Path.of("/wt/shop"));
  }

  @Test
  void stopsStacksWhenTaskLeavesInProgressForCiPolling() {
    var before = TaskStateBuilder.of("shop", "/wt/shop", TaskStatus.IN_PROGRESS).build();
    var after = TaskStateBuilder.of("shop", "/wt/shop", TaskStatus.CI_POLLING).build();

    handOver.observe(new StateWritten(Map.of("ABC-42", before), Map.of("ABC-42", after)));

    assertThat(containers.recorded().suspended()).containsExactly(Path.of("/wt/shop"));
  }

  @Test
  void stopsStacksWhenTaskIsStopped() {
    var before = TaskStateBuilder.of("shop", "/wt/shop", TaskStatus.IN_PROGRESS).build();
    var after =
        before.withWork(w -> w.withStop(new TaskStop(TaskStop.Trigger.ACCEPTANCE_UNREAD, 1, "x")));

    handOver.observe(new StateWritten(Map.of("ABC-42", before), Map.of("ABC-42", after)));

    assertThat(containers.recorded().suspended()).containsExactly(Path.of("/wt/shop"));
  }

  @Test
  void leavesStacksWhenTaskStaysInProgress() {
    var before = TaskStateBuilder.of("shop", "/wt/shop", TaskStatus.IN_PROGRESS).build();

    handOver.observe(new StateWritten(Map.of("ABC-42", before), Map.of("ABC-42", before)));

    assertThat(containers.recorded().suspended()).isEmpty();
  }

  @Test
  void leavesStacksWhenTaskStaysInReviewPending() {
    var held = TaskStateBuilder.of("shop", "/wt/shop", TaskStatus.REVIEW_PENDING).build();

    handOver.observe(new StateWritten(Map.of("ABC-42", held), Map.of("ABC-42", held)));

    assertThat(containers.recorded().suspended()).isEmpty();
  }
}
