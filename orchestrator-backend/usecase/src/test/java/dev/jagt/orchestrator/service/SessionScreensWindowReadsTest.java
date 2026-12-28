package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionScreensBuilder.sessionScreens;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.session.Session;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SessionScreensWindowReadsTest {

  private final WindowScreen windowScreen = mock(WindowScreen.class);
  private final AgentWindows windows = mock(AgentWindows.class);
  private final SessionScreens screens =
      sessionScreens()
          .build(mock(StateService.class), windowScreen, mock(SessionRoles.class), windows);

  @BeforeEach
  void taskLivesInSession() {
    when(windows.session("ABC-42")).thenReturn("jagt-s");
  }

  @Test
  void windowStateIsWhatTheWindowPortSaysOfTheTasksWindowInItsSession() {
    when(windowScreen.taskWindowState("jagt-s", "ABC-42"))
        .thenReturn(new Reading.Read<>(WindowScreen.WindowState.DEAD_SHELL));

    assertThat(screens.windowState("ABC-42"))
        .isEqualTo(new Reading.Read<>(WindowScreen.WindowState.DEAD_SHELL));
  }

  @Test
  void printedAtIsTheLastActivityTheWindowPortReadsForTheTasksWindow() {
    when(windowScreen.lastWindowActivityMillis("jagt-s", "ABC-42"))
        .thenReturn(new Reading.Read<>(4_200L));

    assertThat(screens.printedAt("ABC-42")).isEqualTo(new Reading.Read<>(4_200L));
  }

  @Test
  void agentCommandIsTheReadTheWindowPortAnswersSinceTheGivenMoment() {
    Reading<Session.Command> started = new Reading.Read<>(new Session.Command("claude", 9_000L));
    when(windowScreen.agentCommand("jagt-s", "ABC-42", 8_000L)).thenReturn(started);

    assertThat(screens.agentCommand("ABC-42", 8_000L)).isEqualTo(started);
  }
}
