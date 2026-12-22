package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class WriteDoorInvariantsTest {

  @ParameterizedTest
  @CsvSource({
    "ROUNDS, false, 1",
    "ROUNDS, true, 1",
    "CHECKS, true, 1",
    "DEPLOY_UNREAD, false, 1",
    "CHECKS, false, 0",
    "DEPLOY_UNREAD, true, 0"
  })
  void tellsTickLandingTaskStoppedOnAnotherReadThanItsStopNames(
      TaskStop.Trigger trigger, boolean redOnDeploy, int told) {
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.CI_POLLING)
            .work(w -> w.stop(new TaskStop(trigger, 1L, "stopped")))
            .build();
    TaskMove tick = new TaskMove.Ticked(true, false, true, redOnDeploy, false, false);

    List<TaskEffect> landing = List.of(new TaskEffect.Lands(TaskStatus.REVIEWED));

    assertThat(WriteDoorInvariants.broken(task, tick, landing)).hasSize(told);
  }

  @Test
  void tellsNothingForTickLandingTaskNoStopHolds() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.CI_POLLING).build();
    TaskMove tick = new TaskMove.Ticked(true, false, true, false, false, false);

    List<TaskEffect> landing = List.of(new TaskEffect.Lands(TaskStatus.REVIEWED));

    assertThat(WriteDoorInvariants.broken(task, tick, landing)).isEmpty();
  }

  @Test
  void tellsNothingWhereStoppedTaskTakesMoveThatLandsNothing() {
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.CI_POLLING)
            .work(w -> w.stop(new TaskStop(TaskStop.Trigger.ROUNDS, 1L, "stopped")))
            .build();
    TaskMove tick = new TaskMove.Ticked(true, false, true, false, false, false);

    assertThat(WriteDoorInvariants.broken(task, tick, List.of())).isEmpty();
  }
}
