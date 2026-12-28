package dev.jagt.orchestrator.service.repo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import org.junit.jupiter.api.Test;

class DepartureSessionTest {

  private final SessionScreens screens = mock(SessionScreens.class);
  private final DepartureSession departing =
      new DepartureSession(screens, mock(SessionRelay.class));

  @Test
  void answersRunningWhereTheWindowHoldsAnAgent() {
    when(screens.windowState("ABC-42"))
        .thenReturn(new Reading.Read<>(WindowScreen.WindowState.AGENT_RUNNING));

    assertThat(departing.agentRun("ABC-42")).isInstanceOf(DepartureSession.AgentRun.Running.class);
  }

  @Test
  void answersAbsentWhereTheWindowHoldsNoAgent() {
    when(screens.windowState("ABC-42"))
        .thenReturn(new Reading.Read<>(WindowScreen.WindowState.DEAD_SHELL));

    assertThat(departing.agentRun("ABC-42")).isInstanceOf(DepartureSession.AgentRun.Absent.class);
  }

  @Test
  void answersAbsentWhereNoWindowHoldsTheTask() {
    when(screens.windowState("ABC-42")).thenReturn(new Reading.Gone<>());

    assertThat(departing.agentRun("ABC-42")).isInstanceOf(DepartureSession.AgentRun.Absent.class);
  }

  @Test
  void answersUnreadWithItsCauseWhereTheWindowsCannotBeRead() {
    when(screens.windowState("ABC-42"))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

    assertThat(departing.agentRun("ABC-42"))
        .isEqualTo(new DepartureSession.AgentRun.Unread("unreadable, failed"));
  }
}
