package dev.jagt.orchestrator.task.usage;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.util.List;
import org.junit.jupiter.api.Test;

class DeliveryStageTest {

  private static final long HOUR = 3_600_000L;

  @Test
  void measuresStageFromTheTasksFirstStepNotFromTheClockStart() {
    FinishedTask task =
        FinishedTask.of(
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
                .standing(sb ->
                    sb.history(
                        List.of(
                            new StatusChange(TaskStatus.IN_PROGRESS, 5 * HOUR, null),
                            new StatusChange(TaskStatus.DEPLOYED, 7 * HOUR, null))))
                .build(),
            9 * HOUR);

    assertThat(DeliveryStage.DEPLOYED.elapsed(task)).hasValue(2 * HOUR);
  }

  @Test
  void doneTakesTheWholeTimeTheTaskTook() {
    FinishedTask task =
        FinishedTask.of(
            "ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE).build(), 9 * HOUR);

    assertThat(DeliveryStage.DONE.elapsed(task)).hasValue(9 * HOUR);
  }

  @Test
  void doneIsEmptyWhereTheTaskTookNoTime() {
    FinishedTask task =
        FinishedTask.of("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE).build(), 0L);

    assertThat(DeliveryStage.DONE.elapsed(task)).isEmpty();
  }
}
