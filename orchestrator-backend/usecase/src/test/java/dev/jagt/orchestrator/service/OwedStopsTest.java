package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.StepPolicy.StopRow;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OwedStopsTest {

  @TempDir private Path root;

  @Test
  void keepsBothStopsInTheOrderTheyWereOwed() {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    OwedStops owed = new OwedStops(state, new FakeClock());

    owed.owe("ABC-42", StopRow.MISS.due("no case sends it"));
    owed.owe("ABC-42", StopRow.ACCEPTANCE_FAILED.due("row 3 unmet"));

    assertThat(state.task("ABC-42").orElseThrow().standing().owedStops())
        .extracting(TaskStop::trigger)
        .containsExactly(TaskStop.Trigger.MISS, TaskStop.Trigger.ACCEPTANCE_FAILED);
  }
}
