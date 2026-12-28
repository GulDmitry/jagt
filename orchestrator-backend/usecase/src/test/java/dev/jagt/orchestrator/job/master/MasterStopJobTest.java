package dev.jagt.orchestrator.job.master;

import static dev.jagt.orchestrator.job.master.TestMasterStopJobBuilder.masterStopJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterStopPanel;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class MasterStopJobTest {

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class);
  private final MasterStopPanel panel = mock(MasterStopPanel.class);
  private final MasterStopMoves moves = mock(MasterStopMoves.class);
  private StateService state;

  @BeforeEach
  void openState() {
    state = stateService().withRoot(root).build();
  }

  static Stream<Arguments> neverAskedCases() {
    return Stream.of(
        arguments(
            "stop the human set",
            masterStopJob()
                .withStop(new TaskStop(TaskStop.Trigger.PAUSE, 5, "until the managers answer"))),
        arguments(
            "second stop once the master lifted one since the human's last lift",
            masterStopJob()
                .withStop(new TaskStop(TaskStop.Trigger.STALLED, 9, "3 idle rounds"))
                .withMaster(Master.defaults().withLiftedStops(1))),
        arguments(
            "stop ending on a host read, a kind the master is not asked about",
            masterStopJob()
                .withStop(new TaskStop(TaskStop.Trigger.CHECKS, 5, "checks cannot be read"))),
        arguments("master that only judges", masterStopJob().withMode("judge")),
        arguments(
            "task the master left to the human",
            masterStopJob().withMaster(Master.defaults().withLeft("deploy"))));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("neverAskedCases")
  void asksTheMasterNothingFor(String situation, TestMasterStopJobBuilder scenario) {
    state.putTask("ABC-42", scenario.task());
    when(config.load()).thenReturn(scenario.config());

    scenario.build(config, panel, moves, state, new FakeClock()).runOn(state.tasks());

    verify(panel, never()).ask(anyString(), any(), any());
  }
}
