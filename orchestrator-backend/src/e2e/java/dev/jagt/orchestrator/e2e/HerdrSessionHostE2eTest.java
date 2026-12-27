package dev.jagt.orchestrator.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assumptions.assumeThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.host.Executables;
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
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HerdrSessionHostE2eTest {

  private static final String SESSION =
      "jagt-host-e2e-" + UUID.randomUUID().toString().substring(0, 8);
  private static final Duration TEN_SECONDS = Duration.ofSeconds(10);

  private final Processes processes = new ProcessRunner(new ChildProcesses());
  private final AgentLaunch agentRuntime = mock(AgentLaunch.class);

  @TempDir private Path root;

  private TaskWindows taskWindows;
  private WindowScreen screen;

  @BeforeAll
  static void herdrIsInstalled() {
    assumeThat(Executables.onPath("herdr")).isTrue();
  }

  @BeforeEach
  void startHostInTheTempRoot() {
    when(agentRuntime.sessionCommand(any(), any(), any())).thenReturn("sleep 30");
    HerdrHostWorldModel world = new HerdrHostWorldModel(root, processes, agentRuntime);
    taskWindows = world.getTaskWindows();
    screen = world.getScreen();
  }

  @AfterEach
  void stopAndDeleteTheThrowawaySession() {
    processes.run(null, TEN_SECONDS, List.of("herdr", "--session", SESSION, "server", "stop"));
    processes.run(null, TEN_SECONDS, List.of("herdr", "session", "delete", SESSION));
  }

  @Test
  void leavesOneWindowPerTaskWhenTheSameTaskIsStartedTwice() {
    taskWindows.openTaskWindow(SESSION, "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());
    taskWindows.openTaskWindow(SESSION, "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());

    assertThat(taskWindows.killTaskWindows(SESSION, "ABC-1")).isEqualTo(1);
  }

  @Test
  void readsTheAgentRunningAndThenTheWindowGoneOnceItIsKilled() {
    taskWindows.openTaskWindow(SESSION, "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());

    await()
        .atMost(TEN_SECONDS)
        .untilAsserted(() ->
            assertThat(screen.taskWindowState(SESSION, "ABC-1"))
                .isEqualTo(new Reading.Read<>(WindowScreen.WindowState.AGENT_RUNNING)));
    taskWindows.killTaskWindows(SESSION, "ABC-1");

    assertThat(screen.taskWindowState(SESSION, "ABC-1")).isEqualTo(new Reading.Gone<>());
  }
}
