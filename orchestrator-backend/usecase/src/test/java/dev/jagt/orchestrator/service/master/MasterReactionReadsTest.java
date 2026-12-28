package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import org.junit.jupiter.api.Test;

class MasterReactionReadsTest {

  @Test
  void readsTaskWhoseRoundIsHandedBackAndRuns() {
    boolean reads =
        MasterReaction.reads(TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build());

    assertThat(reads).isTrue();
  }

  @Test
  void readsNoTaskWhoseWorkIsStillInProgress() {
    boolean reads =
        MasterReaction.reads(TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());

    assertThat(reads).isFalse();
  }

  @Test
  void readsNoTaskStoppedWithItsRoundHandedBack() {
    boolean reads =
        MasterReaction.reads(
            TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
                .work(
                    wb -> wb.stop(new TaskStop(TaskStop.Trigger.ROUNDS, 5, "verify sent 3 rounds")))
                .build());

    assertThat(reads).isFalse();
  }
}
