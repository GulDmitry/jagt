package dev.jagt.orchestrator.service.presence;

import static dev.jagt.orchestrator.service.presence.TestSessionProbeBuilder.sessionProbe;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.session.Session;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.stubbing.Answer;

class SessionProbeWindowTest {

  @Test
  void readsWindowHoldingNoAgentAsDeadWithWhatTheAgentPrintedOnItsWayOut() {
    SessionScreens sessions = mock(SessionScreens.class);
    when(sessions.windowState("ABC-1"))
        .thenReturn(new Reading.Read<>(WindowScreen.WindowState.DEAD_SHELL));
    when(sessions.exitTail("ABC-1")).thenReturn(new Reading.Read<>("Error: bad config"));
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.lastActiveAt(9_900_000L))
            .build();

    SessionSign.Read read =
        sessionProbe()
            .build(mock(ConfigService.class), sessions, mock(DowntimeRecord.class))
            .read("ABC-1", task, 300_000, 10_000_000);

    assertThat(read)
        .isEqualTo(
            new SessionSign.Read(
                Session.Window.State.DEAD_SHELL,
                0,
                0,
                9_900_000L,
                300_000,
                "Error: bad config",
                null));
  }

  static Stream<Arguments> windowsWithNoWords() {
    Answer<Reading<String>> printsNothing = _ -> new Reading.Gone<>();
    Answer<Reading<String>> cannotCapture = _ -> new Reading.Unreadable<>(Observation.Cause.FAILED);
    return Stream.of(
        argumentSet(
            "missing window, nothing printed",
            new Reading.Gone<>(),
            Session.Window.State.MISSING,
            printsNothing),
        argumentSet(
            "dead shell, exit not captured",
            new Reading.Read<>(WindowScreen.WindowState.DEAD_SHELL),
            Session.Window.State.DEAD_SHELL,
            cannotCapture));
  }

  @ParameterizedTest
  @MethodSource("windowsWithNoWords")
  void readsWindowHoldingNoAgentWithNoWords(
      Reading<WindowScreen.WindowState> process,
      Session.Window.State expected,
      Answer<Reading<String>> exitTail) {
    SessionScreens sessions = mock(SessionScreens.class);
    when(sessions.windowState("ABC-1")).thenReturn(process);
    when(sessions.exitTail("ABC-1")).thenAnswer(exitTail);
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.lastActiveAt(9_900_000L))
            .build();

    SessionSign.Read read =
        sessionProbe()
            .build(mock(ConfigService.class), sessions, mock(DowntimeRecord.class))
            .read("ABC-1", task, 300_000, 10_000_000);

    assertThat(read.window()).isEqualTo(expected);
    assertThat(read.exitTail()).isNull();
  }
}
