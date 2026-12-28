package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.job.TestTaskTurnsBuilder.taskTurns;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.config.InfraWaitProperties;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.presence.SessionWakes;
import dev.jagt.orchestrator.service.session.LinkRefusals;
import dev.jagt.orchestrator.service.stop.StopDoors;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.turn.TurnDoors;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReportEffectsReproductionTest {

  private final FakeClock clock = new FakeClock();

  @TempDir private Path dir;

  private StateService state;
  private TaskStops stops;
  private ReportEffects effects;

  @BeforeEach
  void wireEffects() {
    state = stateService().withRoot(dir).build();
    stops = taskStops().withRoot(dir).build(state, clock);
    StopDoors doors = taskStops().withRoot(dir).doors(state, clock);
    TurnDoors turns = new TurnDoors(taskTurns().build(state, clock), new TurnMarks(state));
    effects =
        new ReportEffects(
            new SessionWakes(state, turns.marks(), clock),
            turns,
            doors,
            InfraWaitProperties.defaults(),
            mock(LinkRefusals.class));
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
  }

  @Test
  @Tag("scenario:task-stops/the-bug-does-not-show")
  void owesTheNotReproducibleStopWithWhatTheSessionTried() {
    var said =
        new AgentStatusMessage(
            "IN_PROGRESS", "no 500 after 3 tries", "not_reproducible", null, Map.of());

    effects.after(said, "ABC-42");

    assertThat(state.task("ABC-42").orElseThrow().standing().pendingStop())
        .extracting(TaskStop::trigger, TaskStop::evidence)
        .containsExactly(TaskStop.Trigger.NOT_REPRODUCIBLE, "no 500 after 3 tries");
  }

  @Test
  @Tag("scenario:task-stops/the-bug-does-not-show")
  void owesNoStopForReportThatTheBugReproduced() {
    var said =
        new AgentStatusMessage("IN_PROGRESS", "500 on POST /offers", "reproduced", null, Map.of());

    effects.after(said, "ABC-42");

    assertThat(state.task("ABC-42").orElseThrow().standing().pendingStop()).isNull();
  }

  @Test
  @Tag("scenario:task-stops/a-stop-already-stands")
  void owesNoSecondStopWhileOneStands() {
    stops.stop("ABC-42", TaskStop.Trigger.PACE, "too many rounds");
    var said =
        new AgentStatusMessage(
            "IN_PROGRESS", "no 500 on POST /offers", "not_reproducible", null, Map.of());

    effects.after(said, "ABC-42");

    assertThat(state.task("ABC-42").orElseThrow().standing().pendingStop()).isNull();
  }
}
