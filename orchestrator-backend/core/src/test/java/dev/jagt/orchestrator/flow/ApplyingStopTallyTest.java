package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ApplyingStopTallyTest {

  @Test
  void keepsTheCountOfStopAfterHumanLiftsIt() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskStop rounds = new TaskStop(TaskStop.Trigger.ROUNDS, 1, "three rounds");

    TaskState stopped = Applying.apply(task, new TaskEffect.Stops(rounds), null, false, 2L);
    TaskState lifted = Applying.apply(stopped, new TaskEffect.ClearsStop(), null, false, 3L);

    assertThat(lifted.work().stopped()).isFalse();
    assertThat(lifted.standing().stopTally()).isEqualTo(Map.of(TaskStop.Trigger.ROUNDS, 1));
  }

  @Test
  void countsSecondStopOfSameTriggerAsAnother() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskStop first = new TaskStop(TaskStop.Trigger.PACE, 1, "five moves");
    TaskStop second = new TaskStop(TaskStop.Trigger.PACE, 5, "six moves");

    TaskState once = Applying.apply(task, new TaskEffect.Stops(first), null, false, 2L);
    TaskState twice = Applying.apply(once, new TaskEffect.Stops(second), null, false, 6L);

    assertThat(twice.standing().stopTally()).isEqualTo(Map.of(TaskStop.Trigger.PACE, 2));
  }
}
