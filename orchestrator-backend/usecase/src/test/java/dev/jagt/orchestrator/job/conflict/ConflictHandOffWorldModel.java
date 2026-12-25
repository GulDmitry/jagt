package dev.jagt.orchestrator.job.conflict;

import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.deploy.DeployConflicts;
import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.session.SessionLines;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.StepStanding;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;

public final class ConflictHandOffWorldModel {

  private final AgentSessions sessions = mock(AgentSessions.class);
  private final SessionRelay sessionRelay = mock(SessionRelay.class);
  private final ConflictStall stall = mock(ConflictStall.class);
  private final ConflictFinish finish = mock(ConflictFinish.class);
  private final StateService state;
  private final ConflictHandOff handOff;

  public ConflictHandOffWorldModel(Path root) {
    state = stateService().withRoot(root).build();
    StepRelay relay =
        stepRelay()
            .withRoot(root)
            .build(state, sessionRelay, mock(SessionLines.class), new FakeClock());
    StepStanding standing = stepRelay().standing(state, new FakeClock());
    handOff = new ConflictHandOff(standing, new ConflictHandover(sessions, relay), stall, finish);
  }

  public void handle(String taskId, DeployConflicts.WaitingConflict conflict) {
    handOff.handle(taskId, conflict);
  }

  public void alreadyHanded(String taskId) {
    when(stall.handed(taskId)).thenReturn(true);
  }

  public void verifyWatched(String taskId, DeployConflicts.WaitingConflict conflict) {
    verify(stall).watch(taskId, conflict);
  }

  public void verifyFinished(String taskId, Path worktree) {
    verify(finish).press(taskId, worktree);
  }

  public void verifyFinishedNothing() {
    verifyNoInteractions(finish);
  }

  public AgentSessions sessions() {
    return sessions;
  }

  public SessionRelay sessionRelay() {
    return sessionRelay;
  }

  public StateService state() {
    return state;
  }
}
