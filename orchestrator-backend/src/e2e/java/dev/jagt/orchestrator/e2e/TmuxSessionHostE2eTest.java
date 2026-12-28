package dev.jagt.orchestrator.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TmuxSessionHostE2eTest {

  private static final String SESSION =
      "jagt-host-e2e-" + UUID.randomUUID().toString().substring(0, 8);

  private final Processes processes = spy(new ProcessRunner(new ChildProcesses()));
  private final AgentLaunch agentRuntime = mock(AgentLaunch.class);

  private final List<String> listWindows =
      List.of("tmux", "list-windows", "-t", "=" + SESSION, "-F", "#{window_name}");

  @TempDir private Path root;

  private TaskWindows taskWindows;
  private WindowScreen screen;

  @BeforeEach
  void startHostInTheTempRoot() {
    when(agentRuntime.sessionCommand(any(), any(), any())).thenReturn("sleep 30");
    TmuxHostWorldModel world = new TmuxHostWorldModel(root, processes, agentRuntime);
    taskWindows = world.getTaskWindows();
    screen = world.getScreen();
  }

  @AfterEach
  void killTheThrowawaySession() {
    processes.run(
        null, Duration.ofSeconds(10), List.of("tmux", "kill-session", "-t", "=" + SESSION));
  }

  @Test
  void leavesOneWindowPerTaskWhenTheSameTaskIsStartedTwice() {
    taskWindows.openTaskWindow(SESSION, "jagt", "ABC-1", "a1", root, LaunchMode.WORK, Rung.none());
    taskWindows.openTaskWindow(SESSION, "jagt", "ABC-1", "a1", root, LaunchMode.WORK, Rung.none());

    assertThat(processes.run(null, Duration.ofSeconds(10), listWindows).stdout().lines().toList())
        .containsOnlyOnce("ABC-1");
  }

  @Test
  void killsOnlyTheNamedTasksWindowsAndSaysHowMany() {
    taskWindows.openTaskWindow(SESSION, "jagt", "ABC-1", "a1", root, LaunchMode.WORK, Rung.none());
    taskWindows.openTaskWindow(SESSION, "jagt", "ABC-2", "a2", root, LaunchMode.WORK, Rung.none());

    int killed = taskWindows.killTaskWindows(SESSION, "ABC-1");

    assertThat(killed).isEqualTo(1);
    assertThat(processes.run(null, Duration.ofSeconds(10), listWindows).stdout().lines().toList())
        .contains("ABC-2")
        .doesNotContain("ABC-1");
  }

  @Test
  void readsRunningAgentInTwoCommands() {
    taskWindows.openTaskWindow(SESSION, "jagt", "ABC-1", "a1", root, LaunchMode.WORK, Rung.none());
    clearInvocations(processes);

    Reading<WindowScreen.WindowState> state = screen.taskWindowState(SESSION, "ABC-1");

    assertThat(state).isEqualTo(new Reading.Read<>(WindowScreen.WindowState.AGENT_RUNNING));
    verify(processes, times(2)).run(any(), any(), anyList());
  }

  @Test
  void readsWindowsLastActivityInOneCommand() {
    taskWindows.openTaskWindow(SESSION, "jagt", "ABC-1", "a1", root, LaunchMode.WORK, Rung.none());
    clearInvocations(processes);

    Reading<Long> activity = screen.lastWindowActivityMillis(SESSION, "ABC-1");

    assertThat(activity).isInstanceOf(Reading.Read.class);
    verify(processes, times(1)).run(any(), any(), anyList());
  }

  @Test
  void reportsWindowThatWasNeverOpenedAsMissing() {
    taskWindows.openTaskWindow(SESSION, "jagt", "ABC-1", "a1", root, LaunchMode.WORK, Rung.none());

    assertThat(screen.taskWindowState(SESSION, "ABC-9")).isEqualTo(new Reading.Gone<>());
  }

  @Test
  void showsLongTaskNameCutToTenCharactersWhileTheWindowKeepsItWhole() {
    taskWindows.openTaskWindow(
        SESSION, "jagt", "abcservice-1234567890-xyz", "a1", root, LaunchMode.WORK, Rung.none());

    String shown =
        processes
            .run(
                null,
                Duration.ofSeconds(10),
                List.of(
                    "tmux",
                    "display-message",
                    "-p",
                    "-t",
                    "=" + SESSION + ":=abcservice-1234567890-xyz",
                    "#{E:window-status-current-format}"))
            .stdout()
            .strip();

    assertThat(shown).contains("abcservice… (a1)").doesNotContain("1234567890");
    assertThat(processes.run(null, Duration.ofSeconds(10), listWindows).stdout().lines().toList())
        .contains("abcservice-1234567890-xyz");
  }
}
