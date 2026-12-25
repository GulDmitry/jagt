package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.StepPolicy.StopRow;
import dev.jagt.orchestrator.task.stop.StopDue;
import dev.jagt.orchestrator.task.stop.TaskStop;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class StepPolicyStopRowTest {

  @ParameterizedTest
  @CsvSource({
    "STALLED, STALLED",
    "SHIPS, SHIPS",
    "ROUNDS, ROUNDS",
    "PACE, PACE",
    "USAGE_LIMIT, USAGE_LIMIT",
    "MISS, MISS",
    "ACCEPTANCE_UNREAD, ACCEPTANCE_UNREAD",
    "ACCEPTANCE_FAILED, ACCEPTANCE_FAILED",
    "BUDGET, BUDGET",
    "FRESH_STARTS, FRESH_STARTS",
    "WAIT, WAIT",
    "NOT_REPRODUCIBLE, NOT_REPRODUCIBLE",
    "PROTECTED_PATH, PROTECTED_PATH"
  })
  void rowDuesItsTriggerWithTheEvidenceItIsGiven(StopRow row, TaskStop.Trigger trigger) {
    StopDue due = row.due("the rule saw it");

    assertThat(due).isEqualTo(new StopDue(trigger, "the rule saw it"));
  }

  @Test
  void stopBuiltFromDueKeepsItsTriggerEvidenceAndTime() {
    TaskStop stop = StepPolicy.stop(StopRow.PACE.due("21 unattended moves"), 7_000);

    assertThat(stop).isEqualTo(new TaskStop(TaskStop.Trigger.PACE, 7_000, "21 unattended moves"));
  }
}
