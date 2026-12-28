package dev.jagt.orchestrator.job.master;

import static dev.jagt.orchestrator.job.master.TestMasterStopJobBuilder.masterStopJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterStopAnswer;
import dev.jagt.orchestrator.service.master.MasterStopPanel;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.stop.StopDue;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterStopJobUnownedTest {

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class);
  private final MasterStopPanel panel = mock(MasterStopPanel.class);
  private final MasterStopMoves moves = mock(MasterStopMoves.class);
  private StateService state;

  @BeforeEach
  void openState() {
    state = stateService().withRoot(root).build();
  }

  @Test
  void aStopTheMasterLeavesStandsUnownedNamingLiftAndIsNotAskedAgain() {
    TestMasterStopJobBuilder scenario =
        masterStopJob()
            .withStop(new TaskStop(TaskStop.Trigger.SHIPS, 5, "4 ships"))
            .withKind(MasterStopAnswer.Kind.HUMAN)
            .withAdvice("the tree is the human's to judge");
    state.putTask("ABC-42", scenario.task());
    when(config.load()).thenReturn(scenario.config());
    when(panel.ask(anyString(), any(), any())).thenReturn(scenario.answer());
    MasterStopJob job = scenario.build(config, panel, moves, state, new FakeClock());

    job.runOn(state.tasks());
    job.runOn(state.tasks());

    verify(panel, times(1)).ask(anyString(), any(), any());
    verify(moves, never()).lift(anyString());
    verify(moves, atLeastOnce())
        .unowned(
            eq("ABC-42"),
            eq("SHIPS@5"),
            eq(
                new StopDue(
                    TaskStop.Trigger.UNOWNED,
                    "roles.master.mine keeps no lift: the tree is the human's to judge")));
  }

  @Test
  void aStopPastTheMastersOneLiftStandsUnownedNamingLift() {
    TestMasterStopJobBuilder scenario =
        masterStopJob()
            .withStop(new TaskStop(TaskStop.Trigger.STALLED, 9, "3 idle rounds"))
            .withMaster(Master.defaults().withLiftedStops(1));
    state.putTask("ABC-42", scenario.task());
    when(config.load()).thenReturn(scenario.config());

    scenario.build(config, panel, moves, state, new FakeClock()).runOn(state.tasks());

    verify(moves)
        .unowned(
            eq("ABC-42"),
            eq("STALLED@9"),
            eq(
                new StopDue(
                    TaskStop.Trigger.UNOWNED,
                    "roles.master.mine keeps no lift: the Master lifted one stop since your last"
                        + " lift")));
  }

  @Test
  void aStopWhoseLiftMineKeepsStaysTheHumans() {
    TestMasterStopJobBuilder scenario =
        masterStopJob().withMine(List.of("lift")).withMaster(Master.defaults().withLiftedStops(1));
    state.putTask("ABC-42", scenario.task());
    when(config.load()).thenReturn(scenario.config());

    scenario.build(config, panel, moves, state, new FakeClock()).runOn(state.tasks());

    verify(moves, never()).unowned(anyString(), anyString(), any());
  }
}
