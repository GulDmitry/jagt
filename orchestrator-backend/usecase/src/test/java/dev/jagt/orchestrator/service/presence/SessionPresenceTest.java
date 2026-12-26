package dev.jagt.orchestrator.service.presence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.session.Liveness;
import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class SessionPresenceTest {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  @TempDir private Path root;

  private OrchestratorProperties properties;
  private StateService state;
  private final SessionProbe probe = mock(SessionProbe.class);

  @BeforeEach
  void putsShippingTask() {
    properties =
        OrchestratorProperties.defaults()
            .withRoot(root.toString())
            .withStateFile(root.resolve("state.json").toString());
    state =
        new StateService(
            new JsonMapper(),
            new OrchestratorPaths(properties, FakeHost.machine()).layout(),
            REDUCER,
            _ -> {});
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.SHIPPING).build());
  }

  @Test
  void answersLiveFromTheWindowTheReadFound() {
    when(probe.read(anyString(), any(), anyLong(), anyLong()))
        .thenReturn(
            new SessionSign.Read(Session.Window.State.RUNNING, 0, 0, 0, 300_000, null, null));

    assertThat(new SessionPresence(state, probe, properties, new FakeClock()).agentLive("ABC-1"))
        .isEqualTo(new Reading.Read<>(true));
  }

  @Test
  void answersNotLiveAndRecordsTheEndWhereTheWindowHoldsNoAgent() {
    when(probe.read(anyString(), any(), anyLong(), anyLong()))
        .thenReturn(
            new SessionSign.Read(
                Session.Window.State.DEAD_SHELL, 0, 0, 0, 300_000, "exit 1", null));

    Reading<Boolean> live =
        new SessionPresence(state, probe, properties, new FakeClock()).agentLive("ABC-1");

    assertThat(live).isEqualTo(new Reading.Read<>(false));
    assertThat(Liveness.phase(state.task("ABC-1").orElseThrow().work().session()))
        .isEqualTo(SessionPhase.GONE);
  }

  @Test
  void saysItCannotTellWhereTheWindowsCannotBeListed() {
    when(probe.read(anyString(), any(), anyLong(), anyLong()))
        .thenThrow(new WindowsUnreadable("tmux timed out"));
    SessionPresence presence = new SessionPresence(state, probe, properties, new FakeClock());

    assertThat(presence.agentLive("ABC-1"))
        .isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
  }

  @Test
  void keepsTheSessionThatStartedOverWhileItsWindowWasRead() {
    when(probe.read(anyString(), any(), anyLong(), anyLong()))
        .thenAnswer(_ -> {
          state.updateTask("ABC-1", REDUCER.turns()::sessionStartedOver);
          return new SessionSign.Read(
              Session.Window.State.DEAD_SHELL, 0, 0, 0, 300_000, "exit 1", null);
        });
    SessionPresence presence = new SessionPresence(state, probe, properties, new FakeClock());

    assertThat(presence.agentLive("ABC-1"))
        .isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
    assertThat(Liveness.phase(state.task("ABC-1").orElseThrow().work().session()))
        .isNotEqualTo(SessionPhase.GONE);
  }
}
