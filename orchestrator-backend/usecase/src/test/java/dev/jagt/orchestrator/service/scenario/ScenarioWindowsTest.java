package dev.jagt.orchestrator.service.scenario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.assistant.CheckerReader;
import dev.jagt.orchestrator.port.terminal.CommandWindows;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ScenarioWindowsTest {

  private final TaskWindows taskWindows = mock(TaskWindows.class);
  private final WindowScreen windowScreen = mock(WindowScreen.class);
  private final CommandWindows commandWindows = mock(CommandWindows.class);
  private final ConfigService config = mock(ConfigService.class);
  private final AgentLaunch agent = mock(AgentLaunch.class);
  private final ScenarioWindows windows =
      new ScenarioWindows(taskWindows, windowScreen, commandWindows, config, agent);
  private final CheckerReader.Workspace workspace =
      new CheckerReader.Workspace(Path.of("/ws"), List.of());

  @BeforeEach
  void configAndHostAreReady() {
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(windowScreen.taskWindowState(anyString(), anyString())).thenReturn(new Reading.Gone<>());
    when(taskWindows.sessionName(any())).thenReturn("jagt");
    when(agent.workspaceCommand(Path.of("/ws"), "", "go", workspace)).thenReturn("line");
  }

  @Test
  void opensTheSessionInTheWorkspaceNamedForItsProject() {
    when(agent.workspaceCommand(Path.of("/ws"), "sonnet", "go", workspace)).thenReturn("line");

    windows.open("alpha", "sonnet", "go", workspace);

    verify(commandWindows)
        .openShellWindow("jagt", "jagt", "acceptance-alpha", Path.of("/ws"), "line");
  }

  @Test
  void takesNoFocusWhereItOpensTheSessionUnasked() {

    windows.open("alpha", "", "go", workspace);

    verify(taskWindows, never()).focusTaskWindow(anyString(), anyString(), anyString());
  }

  @Test
  void focusesTheRunningSessionAndOpensNoSecond() {
    when(windowScreen.taskWindowState("jagt", "acceptance-alpha"))
        .thenReturn(new Reading.Read<>(WindowScreen.WindowState.AGENT_RUNNING));
    when(taskWindows.focusTaskWindow("jagt", "jagt", "acceptance-alpha")).thenReturn(true);

    String said = windows.open("alpha", "", "go", workspace);

    assertThat(said).contains("already runs");
    verify(commandWindows, never())
        .openShellWindow(anyString(), anyString(), anyString(), any(), anyString());
  }

  @Test
  void opensAgainWhereOnlyTheShellOfAnEndedSessionIsLeft() {
    when(windowScreen.taskWindowState("jagt", "acceptance-alpha"))
        .thenReturn(new Reading.Read<>(WindowScreen.WindowState.DEAD_SHELL));

    windows.open("alpha", "", "go", workspace);

    verify(commandWindows)
        .openShellWindow("jagt", "jagt", "acceptance-alpha", Path.of("/ws"), "line");
  }

  @Test
  void logsGoneOnceWhereTheWindowClosesAfterRunning() {
    windows.open("p0", "", "go", workspace);
    when(windowScreen.taskWindowState("jagt", "acceptance-p0"))
        .thenReturn(new Reading.Read<>(WindowScreen.WindowState.AGENT_RUNNING))
        .thenReturn(new Reading.Gone<>());

    try (FakeLogCapture log = new FakeLogCapture(ScenarioWindows.class)) {
      windows.watch();
      windows.watch();
      windows.watch();

      assertThat(log.events())
          .filteredOn(e -> "acceptance session ended".equals(e.getMessage()))
          .singleElement()
          .satisfies(e ->
              assertThat(e.getKeyValuePairs())
                  .anySatisfy(kv -> assertThat(kv.key + "=" + kv.value).isEqualTo("ending=gone")));
    }
  }

  @Test
  void logsFailedWhereTheAgentLeavesItsShellWithoutEverRunning() {
    windows.open("p3", "", "go", workspace);
    when(windowScreen.taskWindowState("jagt", "acceptance-p3"))
        .thenReturn(new Reading.Read<>(WindowScreen.WindowState.DEAD_SHELL));

    try (FakeLogCapture log = new FakeLogCapture(ScenarioWindows.class)) {
      windows.watch();

      assertThat(log.events())
          .filteredOn(e -> "acceptance session ended".equals(e.getMessage()))
          .singleElement()
          .satisfies(e ->
              assertThat(e.getKeyValuePairs())
                  .anySatisfy(
                      kv -> assertThat(kv.key + "=" + kv.value).isEqualTo("ending=failed")));
    }
  }

  @Test
  void logsNothingWhereTheWindowIsNotYetThereToRead() {
    windows.open("p4", "", "go", workspace);
    when(windowScreen.taskWindowState("jagt", "acceptance-p4")).thenReturn(new Reading.Gone<>());

    try (FakeLogCapture log = new FakeLogCapture(ScenarioWindows.class)) {
      windows.watch();

      assertThat(log.events())
          .filteredOn(e -> "acceptance session ended".equals(e.getMessage()))
          .isEmpty();
    }
  }

  @Nested
  class WhereTheAgentLeavesItsShellAfterRunning {

    @BeforeEach
    void theWindowRunsThenLeavesItsShell() {
      windows.open("p1", "", "go", workspace);
      when(windowScreen.taskWindowState("jagt", "acceptance-p1"))
          .thenReturn(new Reading.Read<>(WindowScreen.WindowState.AGENT_RUNNING))
          .thenReturn(new Reading.Read<>(WindowScreen.WindowState.DEAD_SHELL));
    }

    @Test
    void logsFinishedWithWhatTheAgentPrintedWhereItLeavesItsShellAfterRunning() {
      when(windowScreen.exitTail("jagt", "acceptance-p1"))
          .thenReturn(new Reading.Read<>("Goodbye"));

      try (FakeLogCapture log = new FakeLogCapture(ScenarioWindows.class)) {
        windows.watch();
        windows.watch();

        assertThat(log.events())
            .filteredOn(e -> "acceptance session ended".equals(e.getMessage()))
            .singleElement()
            .satisfies(e ->
                assertThat(e.getKeyValuePairs())
                    .anySatisfy(
                        kv -> assertThat(kv.key + "=" + kv.value).isEqualTo("ending=finished"))
                    .anySatisfy(
                        kv -> assertThat(kv.key + "=" + kv.value).isEqualTo("cause=Goodbye")));
      }
    }

    @Test
    void namesNoCauseWhereTheAgentPrintedNothingOnItsWayOut() {
      when(windowScreen.exitTail("jagt", "acceptance-p1")).thenReturn(new Reading.Read<>("  "));

      try (FakeLogCapture log = new FakeLogCapture(ScenarioWindows.class)) {
        windows.watch();
        windows.watch();

        assertThat(log.events())
            .filteredOn(e -> "acceptance session ended".equals(e.getMessage()))
            .hasSize(1)
            .flatExtracting(ILoggingEvent::getKeyValuePairs)
            .noneMatch(kv -> "cause".equals(kv.key));
      }
    }
  }
}
