package dev.jagt.orchestrator.service.presence;

import static dev.jagt.orchestrator.service.presence.TestSessionProbeBuilder.sessionProbe;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.source.ConfigSource;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.session.Session;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class SessionProbePollingTest {

  private final SessionScreens running = mock(SessionScreens.class);

  @BeforeEach
  void everyWindowRunsAnAgent() {
    when(running.windowState(anyString()))
        .thenReturn(new Reading.Read<>(WindowScreen.WindowState.AGENT_RUNNING));
  }

  @Nested
  class PrintPolling {
    @Test
    void asksNoPrintWhileTheFreeSignsAreFresh() {
      SessionScreens sessions = mock(SessionScreens.class);
      when(sessions.windowState(anyString()))
          .thenReturn(new Reading.Read<>(WindowScreen.WindowState.AGENT_RUNNING));
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.lastActiveAt(9_900_000L))
              .build();
      SessionProbe probe =
          sessionProbe().build(mock(ConfigService.class), sessions, mock(DowntimeRecord.class));

      SessionSign.Read read = probe.read("ABC-1", task, 300_000, 10_000_000);

      assertThat(read.window()).isEqualTo(Session.Window.State.RUNNING);
      verify(sessions, never()).printedAt(anyString());
    }

    @Test
    void asksNoPrintWhileFailureStands() {
      SessionScreens sessions = mock(SessionScreens.class);
      when(sessions.windowState(anyString()))
          .thenReturn(new Reading.Read<>(WindowScreen.WindowState.AGENT_RUNNING));
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.lastActiveAt(1_000L))
              .work(wb ->
                  wb.session(
                      Session.defaults()
                          .withHalt(new Session.Halt(Session.Halt.Kind.FAILED, 9_990_000L, null))))
              .build();
      SessionProbe probe =
          sessionProbe().build(mock(ConfigService.class), sessions, mock(DowntimeRecord.class));

      probe.read("ABC-1", task, 300_000, 10_000_000);

      verify(sessions, never()).printedAt(anyString());
    }
  }

  @Nested
  class ConfigAndWindowFailures {
    @Test
    void keepsAnIntervalWhenTheConfigCannotBeReadAtAll() {
      ConfigService config = mock(ConfigService.class);
      when(config.load())
          .thenThrow(new ConfigSource.Unreadable("config.json is half-written", null));

      Duration every = sessionProbe().build(config, running, mock(DowntimeRecord.class)).every();

      assertThat(every).isEqualTo(Duration.ofMinutes(10));
    }

    @Test
    void stillReadsWhileTheConfigFileCannotBeRead() {
      ConfigService config = mock(ConfigService.class);
      when(config.load())
          .thenThrow(new ConfigSource.Unreadable("config.json is half-written", null));
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.lastActiveAt(9_900_000L))
              .build();

      SessionSign.Read read =
          sessionProbe()
              .build(config, running, mock(DowntimeRecord.class))
              .read("ABC-1", task, 300_000, 10_000_000);

      assertThat(read.staleAfter()).isEqualTo(300_000);
    }

    @Test
    void readsNothingFromWindowListThatCannotBeRead() {
      ConfigService config = mock(ConfigService.class);
      when(config.load()).thenReturn(ConfigFile.defaults());
      SessionScreens sessions = mock(SessionScreens.class);
      when(sessions.windowState(anyString()))
          .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.lastActiveAt(9_000_000L))
              .build();
      SessionProbe probe = sessionProbe().build(config, sessions, mock(DowntimeRecord.class));

      assertThatThrownBy(() -> probe.read("ABC-1", task, 300_000, 10_000_000))
          .isInstanceOf(WindowsUnreadable.class);
    }
  }
}
