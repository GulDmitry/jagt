package dev.jagt.orchestrator.service.presence;

import static dev.jagt.orchestrator.service.presence.TestSessionProbeBuilder.sessionProbe;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SessionProbeUnreadLogTest {

  private final SessionScreens sessions = mock(SessionScreens.class);
  private final SessionProbe probe =
      sessionProbe().build(mock(ConfigService.class), sessions, mock(DowntimeRecord.class));
  private final TaskState working =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
          .build()
          .withWork(w -> w.withSession(Session.defaults().withWorkStartedAt(8_000_000L)));

  @BeforeEach
  void nothingIsPrinted() {
    when(sessions.printedAt(anyString())).thenReturn(new Reading.Gone<>());
  }

  @Test
  void warnsOnceWhereTheProcessTreeCannotBeRead() {
    when(sessions.windowState(anyString()))
        .thenReturn(new Reading.Read<>(WindowScreen.WindowState.AGENT_RUNNING));
    when(sessions.agentCommand(anyString(), anyLong()))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

    try (FakeLogCapture log = new FakeLogCapture(SessionProbe.class)) {
      probe.read("ABC-1", working, 300_000, 10_000_000);

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(event.getMessage()).isEqualTo("command unread");
          });
    }
  }

  @Test
  void logsNothingWhereTheAgentRunsNoCommand() {
    when(sessions.windowState(anyString()))
        .thenReturn(new Reading.Read<>(WindowScreen.WindowState.AGENT_RUNNING));
    when(sessions.agentCommand(anyString(), anyLong())).thenReturn(new Reading.Gone<>());

    try (FakeLogCapture log = new FakeLogCapture(SessionProbe.class)) {
      probe.read("ABC-1", working, 300_000, 10_000_000);

      assertThat(log.events()).isEmpty();
    }
  }

  @Test
  void warnsOnceWhereTheExitOfTheAgentCannotBeCaptured() {
    when(sessions.windowState(anyString()))
        .thenReturn(new Reading.Read<>(WindowScreen.WindowState.DEAD_SHELL));
    when(sessions.exitTail(anyString()))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

    try (FakeLogCapture log = new FakeLogCapture(SessionProbe.class)) {
      probe.read("ABC-1", working, 300_000, 10_000_000);

      assertThat(log.events())
          .extracting(ILoggingEvent::getMessage)
          .containsExactly("exit tail unread");
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "  \n"})
  void logsNothingWhereTheAgentPrintedNothingOnItsWayOut(String printed) {
    when(sessions.windowState(anyString()))
        .thenReturn(new Reading.Read<>(WindowScreen.WindowState.DEAD_SHELL));
    when(sessions.exitTail(anyString())).thenReturn(new Reading.Read<>(printed));

    try (FakeLogCapture log = new FakeLogCapture(SessionProbe.class)) {
      assertThat(probe.read("ABC-1", working, 300_000, 10_000_000).exitTail()).isNull();
      assertThat(log.events()).isEmpty();
    }
  }

  @Test
  void logsNothingWhereTheWindowHoldsNoTailToRead() {
    when(sessions.windowState(anyString())).thenReturn(new Reading.Gone<>());
    when(sessions.exitTail(anyString())).thenReturn(new Reading.Gone<>());

    try (FakeLogCapture log = new FakeLogCapture(SessionProbe.class)) {
      probe.read("ABC-1", working, 300_000, 10_000_000);

      assertThat(log.events()).isEmpty();
    }
  }
}
