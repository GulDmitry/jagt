package dev.jagt.orchestrator.task.turn;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop.Trigger;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class StandingStopTallyTest {

  @Test
  void countsEachStopPerTriggerAcrossRepeats() {
    Standing standing =
        Standing.builder()
            .build()
            .stopped(Trigger.MISS)
            .stopped(Trigger.ROUNDS)
            .stopped(Trigger.MISS);

    assertThat(standing.stopTally()).isEqualTo(Map.of(Trigger.MISS, 2, Trigger.ROUNDS, 1));
  }

  @Test
  void countsNoStopOnStandingNeverStopped() {
    assertThat(Standing.builder().build().stopTally()).isEmpty();
  }

  @Test
  void keepsTheTallyThroughWriteAndReadOfTheTask() {
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.stopTally(Map.of(Trigger.MISS, 2)))
            .build();
    JsonMapper mapper = new JsonMapper();

    TaskState read = mapper.readValue(mapper.writeValueAsString(task), TaskState.class);

    assertThat(read.standing().stopTally()).isEqualTo(Map.of(Trigger.MISS, 2));
  }
}
