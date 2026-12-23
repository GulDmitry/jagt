package dev.jagt.orchestrator.service.presence;

import static dev.jagt.orchestrator.service.presence.TestSessionProbeBuilder.sessionProbe;
import static dev.jagt.orchestrator.testing.TestSessionRolesBuilder.sessionRoles;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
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
import java.util.Optional;
import java.util.OptionalLong;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.stubbing.Answer;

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
          sessionProbe().build(mock(ConfigService.class), running, mock(DowntimeRecord.class));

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
      SessionProbe probe =
          sessionProbe()
              .build(
                  mock(ConfigService.class),
                  running,
                  sessionRoles().withTranscript(runtime).build(),
                  mock(DowntimeRecord.class));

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
          sessionProbe()
              .build(config, sessions, mock(DowntimeRecord.class))
              .read("ABC-1", task, 300_000, 10_000_000);

      assertThat(read)
          .isEqualTo(
              new SessionSign.Read(
                  Session.Window.State.RUNNING, 9_990_000L, 0, 9_700_000L, 300_000, null));
    }

    @Test
    void leavesTheTimeJagtWasDownOutOfTheSessionsSilence() {
      ConfigService config = mock(ConfigService.class);
      when(config.load()).thenReturn(ConfigFile.defaults());
      SessionScreens sessions = mock(SessionScreens.class);
      when(sessions.windowState(anyString())).thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
      when(sessions.printedAt(anyString())).thenReturn(8_400_000L);
      DowntimeRecord downtimes = mock(DowntimeRecord.class);
      when(downtimes.overlap(1_000_000L, 8_500_000L)).thenReturn(7_300_000L);
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.lastActiveAt(1_000_000L))
              .build();

      SessionSign.Read read =
          sessionProbe().build(config, sessions, downtimes).read("ABC-1", task, 300_000, 8_500_000);

      assertThat(read)
          .isEqualTo(
              new SessionSign.Read(
                  Session.Window.State.RUNNING, 0, 0, 1_000_000L, 7_600_000L, null));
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
          sessionProbe()
              .build(mock(ConfigService.class), sessions, mock(DowntimeRecord.class))
              .read("ABC-1", task, 300_000, 10_000_000);

      assertThat(read)
          .isEqualTo(
              new SessionSign.Read(
                  Session.Window.State.DEAD_SHELL, 0, 0, 9_900_000L, 300_000, "Error: bad config"));
    }

    static Stream<Arguments> windowsWithNoWords() {
      Answer<Optional<String>> printsNothing = _ -> Optional.empty();
      Answer<Optional<String>> cannotCapture =
          _ -> {
            throw new IllegalStateException("no capture");
          };
      return Stream.of(
          argumentSet(
              "missing window, nothing printed",
              WindowScreen.WindowState.MISSING,
              Session.Window.State.MISSING,
              printsNothing),
          argumentSet(
              "dead shell, exit not captured",
              WindowScreen.WindowState.DEAD_SHELL,
              Session.Window.State.DEAD_SHELL,
              cannotCapture));
    }

    @ParameterizedTest
    @MethodSource("windowsWithNoWords")
    void readsWindowHoldingNoAgentWithNoWords(
        WindowScreen.WindowState process,
        Session.Window.State expected,
        Answer<Optional<String>> exitTail) {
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
}
