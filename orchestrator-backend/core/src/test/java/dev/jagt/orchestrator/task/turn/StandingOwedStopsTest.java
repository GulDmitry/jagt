package dev.jagt.orchestrator.task.turn;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.stop.TaskStop;
import org.junit.jupiter.api.Test;

class StandingOwedStopsTest {

  @Test
  void readsTheOldestStopOwedWhereTwoAreOwed() {
    TaskStop miss = new TaskStop(TaskStop.Trigger.MISS, 1, "no case");
    TaskStop failed = new TaskStop(TaskStop.Trigger.ACCEPTANCE_FAILED, 2, "row 3");

    Standing standing = Standing.builder().build().withOwedStop(miss).withOwedStop(failed);

    assertThat(standing.pendingStop()).isEqualTo(miss);
  }

  @Test
  void readsNoStopWhereNoneIsOwed() {
    Standing standing = Standing.builder().build();

    assertThat(standing.pendingStop()).isNull();
  }

  @Test
  void dropsOnlyTheOldestOwedStopOfTheTriggerWrittenAndKeepsTheRest() {
    TaskStop miss = new TaskStop(TaskStop.Trigger.MISS, 1, "no case");
    TaskStop failed = new TaskStop(TaskStop.Trigger.ACCEPTANCE_FAILED, 2, "row 3");
    TaskStop missAgain = new TaskStop(TaskStop.Trigger.MISS, 3, "no case again");
    Standing standing =
        Standing.builder().build().withOwedStop(miss).withOwedStop(failed).withOwedStop(missAgain);

    Standing written = standing.withoutOwedStop(TaskStop.Trigger.MISS);

    assertThat(written.owedStops()).containsExactly(failed, missAgain);
  }

  @Test
  void keepsEveryOwedStopWhereNoneIsOfTheTriggerWritten() {
    TaskStop failed = new TaskStop(TaskStop.Trigger.ACCEPTANCE_FAILED, 2, "row 3");
    Standing standing = Standing.builder().build().withOwedStop(failed);

    Standing written = standing.withoutOwedStop(TaskStop.Trigger.MISS);

    assertThat(written.owedStops()).containsExactly(failed);
  }

  @Test
  void dropsEveryOwedStopWhileOneStands() {
    Standing standing =
        Standing.builder()
            .build()
            .withOwedStop(new TaskStop(TaskStop.Trigger.MISS, 1, "no case"))
            .withOwedStop(new TaskStop(TaskStop.Trigger.ACCEPTANCE_FAILED, 2, "row 3"));

    assertThat(standing.withoutOwedStops().owedStops()).isEmpty();
  }
}
