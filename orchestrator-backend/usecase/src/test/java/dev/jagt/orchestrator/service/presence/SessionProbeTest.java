package dev.jagt.orchestrator.service.presence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.source.ConfigSource;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SessionProbeTest {

  private final SessionScreens running = mock(SessionScreens.class);

  @BeforeEach
  void everyWindowRunsAnAgent() {
    when(running.windowState(anyString())).thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
  }

  @Nested
  class LogAndPrintReads {
    @Test
    void readsTheLogFileTheSessionRecordNames(@TempDir Path root) throws Exception {
      Path log = Files.writeString(root.resolve("session.jsonl"), "{}");
      Files.setLastModifiedTime(log, FileTime.fromMillis(9_990_000L));
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.lastActiveAt(9_000_000L))
              .build()
              .withWork(w -> w.withSession(Session.defaults().withLog(log.toString())));
      SessionProbe probe =
          new SessionProbe(mock(ConfigService.class), running, mock(AgentTranscript.class));

      assertThat(probe.read("ABC-1", task, 300_000, 10_000_000).logAt()).isEqualTo(9_990_000L);
    }

    @Test
    void doesNotLetTheFileTheRecordNamesOutrankFresherOne(@TempDir Path root) throws Exception {
      Path stale = Files.writeString(root.resolve("earlier.jsonl"), "{}");
      Files.setLastModifiedTime(stale, FileTime.fromMillis(9_000_000L));
      AgentTranscript runtime = mock(AgentTranscript.class);
      when(runtime.lastSessionActivity(any())).thenReturn(OptionalLong.of(9_990_000L));
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.lastActiveAt(9_000_000L))
              .build()
              .withWork(w -> w.withSession(Session.defaults().withLog(stale.toString())));
      SessionProbe probe = new SessionProbe(mock(ConfigService.class), running, runtime);

      assertThat(probe.read("ABC-1", task, 300_000, 10_000_000).logAt()).isEqualTo(9_990_000L);
    }

    @Test
    void takesTerminalOutputIntoTheReadOnceEverythingCheaperReadsStale() {
      ConfigService config = mock(ConfigService.class);
      when(config.load()).thenReturn(ConfigFile.defaults());
      SessionScreens sessions = mock(SessionScreens.class);
      when(sessions.windowState(anyString())).thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
      when(sessions.printedAt(anyString())).thenReturn(9_990_000L);
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.lastActiveAt(9_700_000L))
              .build();

      SessionSign.Read read =
          new SessionProbe(config, sessions, mock(AgentTranscript.class))
              .read("ABC-1", task, 300_000, 10_000_000);

      assertThat(read)
          .isEqualTo(
              new SessionSign.Read(
                  Session.Window.State.RUNNING, 9_990_000L, 0, 9_700_000L, 300_000, null));
    }

    @Test
    void readsWindowHoldingNoAgentAsDeadWithWhatTheAgentPrintedOnItsWayOut() {
      SessionScreens sessions = mock(SessionScreens.class);
      when(sessions.windowState("ABC-1")).thenReturn(WindowScreen.WindowState.DEAD_SHELL);
      when(sessions.exitTail("ABC-1")).thenReturn(Optional.of("Error: bad config"));
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.lastActiveAt(9_900_000L))
              .build();

      SessionSign.Read read =
          new SessionProbe(mock(ConfigService.class), sessions, mock(AgentTranscript.class))
              .read("ABC-1", task, 300_000, 10_000_000);

      assertThat(read)
          .isEqualTo(
              new SessionSign.Read(
                  Session.Window.State.DEAD_SHELL, 0, 0, 9_900_000L, 300_000, "Error: bad config"));
    }

    @Test
    void readsMissingWindowAsMissingWithNoWords() {
      SessionScreens sessions = mock(SessionScreens.class);
      when(sessions.windowState("ABC-1")).thenReturn(WindowScreen.WindowState.MISSING);
      when(sessions.exitTail("ABC-1")).thenReturn(Optional.empty());
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.lastActiveAt(9_900_000L))
              .build();

      SessionSign.Read read =
          new SessionProbe(mock(ConfigService.class), sessions, mock(AgentTranscript.class))
              .read("ABC-1", task, 300_000, 10_000_000);

      assertThat(read.window()).isEqualTo(Session.Window.State.MISSING);
      assertThat(read.exitTail()).isNull();
    }
  }

  @Nested
  class PrintPolling {
    @Test
    void asksNoPrintWhileTheFreeSignsAreFresh() {
      SessionScreens sessions = mock(SessionScreens.class);
      when(sessions.windowState(anyString())).thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.lastActiveAt(9_900_000L))
              .build();
      SessionProbe probe =
          new SessionProbe(mock(ConfigService.class), sessions, mock(AgentTranscript.class));

      SessionSign.Read read = probe.read("ABC-1", task, 300_000, 10_000_000);

      assertThat(read.window()).isEqualTo(Session.Window.State.RUNNING);
      verify(sessions, never()).printedAt(anyString());
    }

    @Test
    void asksNoPrintWhileFailureStands() {
      SessionScreens sessions = mock(SessionScreens.class);
      when(sessions.windowState(anyString())).thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.lastActiveAt(1_000L))
              .work(wb ->
                  wb.session(
                      Session.defaults()
                          .withHalt(new Session.Halt(Session.Halt.Kind.FAILED, 9_990_000L, null))))
              .build();
      SessionProbe probe =
          new SessionProbe(mock(ConfigService.class), sessions, mock(AgentTranscript.class));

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

      Duration every = new SessionProbe(config, running, mock(AgentTranscript.class)).every();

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
          new SessionProbe(config, running, mock(AgentTranscript.class))
              .read("ABC-1", task, 300_000, 10_000_000);

      assertThat(read.staleAfter()).isEqualTo(300_000);
    }

    @Test
    void readsNothingFromWindowListThatCannotBeRead() {
      ConfigService config = mock(ConfigService.class);
      when(config.load()).thenReturn(ConfigFile.defaults());
      SessionScreens sessions = mock(SessionScreens.class);
      when(sessions.windowState(anyString())).thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
      when(sessions.windowState(anyString()))
          .thenThrow(
              new WindowsUnreadable("tmux list-windows jagt failed (exit 1): server timed out"));
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.lastActiveAt(9_000_000L))
              .build();
      SessionProbe probe = new SessionProbe(config, sessions, mock(AgentTranscript.class));

      assertThatThrownBy(() -> probe.read("ABC-1", task, 300_000, 10_000_000))
          .isInstanceOf(WindowsUnreadable.class);
    }
  }
}
