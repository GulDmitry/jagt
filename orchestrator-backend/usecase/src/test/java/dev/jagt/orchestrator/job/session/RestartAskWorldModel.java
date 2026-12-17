package dev.jagt.orchestrator.job.session;

import static dev.jagt.orchestrator.job.TestTaskTurnsBuilder.taskTurns;
import static dev.jagt.orchestrator.job.session.TestRestartAskJobBuilder.restartAskJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.service.SessionActivity;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.TaskTurns;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.nio.file.Path;
import lombok.Getter;

/** A restarted jagt with one task on its first turn. */
@Getter
public final class RestartAskWorldModel {

  private final Path root;
  private final SessionActivity activity = mock(SessionActivity.class);
  private final AgentPresence presence = mock(AgentPresence.class);
  private final StepRelay relay = mock(StepRelay.class);
  private final FakeJobFaults faults = new FakeJobFaults();
  private final StateService state;
  private final TaskTurns turns;
  private RestartAskJob job;

  public RestartAskWorldModel(Path root) {
    this.root = root;
    state = stateService().withRoot(root).build();
    turns = taskTurns().build(state, new FakeClock());
    restart();
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    turns.opened("ABC-42", "start", "digest", TaskStatus.IN_PROGRESS);
  }

  public void restart() {
    job = restartAskJob().withRoot(root).build(activity, presence, relay, new FakeClock(), faults);
  }
}
