package dev.jagt.orchestrator.job.conflict;

import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.job.TestWaitingConflictBuilder.waitingConflict;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.session.SessionLines;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.StepStanding;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConflictHandOffTest {

  private final AgentSessions sessions = mock(AgentSessions.class);
  private final SessionRelay sessionRelay = mock(SessionRelay.class);
  private final ConflictStall stall = mock(ConflictStall.class);
  private final ConflictFinish finish = mock(ConflictFinish.class);

  @TempDir private Path root;

  private ConflictHandOff handOff;

  @BeforeEach
  void setUp() {
    StateService state = stateService().withRoot(root).build();
    StepRelay relay =
        stepRelay()
            .withRoot(root)
            .build(state, sessionRelay, mock(SessionLines.class), new FakeClock());
    StepStanding standing = stepRelay().standing(state, new FakeClock());
    handOff = new ConflictHandOff(standing, new ConflictHandover(sessions, relay), stall, finish);
  }

  @Test
  void handsConflictOnlyOnce() {
    when(stall.handed("ABC-42")).thenReturn(true);

    handOff.handle("ABC-42", waitingConflict().build());

    verify(sessionRelay, never()).writeTaskContext(eq("ABC-42"), anyString());
  }

  @Test
  void watchesHandedConflictForProgress() {
    var conflict = waitingConflict().build();
    when(stall.handed("ABC-42")).thenReturn(true);

    handOff.handle("ABC-42", conflict);

    verify(stall).watch("ABC-42", conflict);
  }

  @Test
  void finishesNothingWhilePathsRemainUnstaged() {
    when(stall.handed("ABC-42")).thenReturn(true);

    handOff.handle("ABC-42", waitingConflict().build());

    verifyNoInteractions(finish);
  }

  @Test
  void finishesTheDeployOnceTheResolutionIsStagedInFull() {
    handOff.handle(
        "ABC-42",
        waitingConflict()
            .withStagedInFull(true)
            .withProgress(new Conflict.Progress(0, 7, "d"))
            .build());

    verify(finish).press("ABC-42", Path.of("/src/ABC-42-deploy"));
  }
}
