package dev.jagt.orchestrator.adapter.terminal;

import static dev.jagt.orchestrator.testing.TestCliDriverBuilder.cliDriver;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.service.session.CliDrivers;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AgentWindowCommandsTest {

  private final AgentLaunch running = mock(AgentLaunch.class);
  private final AgentLaunch codex = mock(AgentLaunch.class);
  private final AgentRuntime codexIdentity = mock(AgentRuntime.class);
  private final AgentWindowCommands commands =
      new AgentWindowCommands(
          running,
          new CliDrivers(
              List.of(cliDriver("codex").withIdentity(codexIdentity).withLaunch(codex).build())));
  private final Path worktree = Path.of("/wt");

  @BeforeEach
  void codexIsDriven() {
    when(codexIdentity.cli()).thenReturn("codex");
  }

  @Test
  void startsTheSessionInTheCliTheRungNames() {
    Rung rung = new Rung("codex", "gpt", "");
    when(codex.sessionCommand(worktree, LaunchMode.WORK, rung)).thenReturn("codex-line");

    String line = commands.open(worktree, LaunchMode.WORK, rung);

    assertThat(line).isEqualTo("codex-line");
    verify(codex).beforeLaunch(worktree);
  }

  @Test
  void startsTheSessionInTheRunningCliWhenTheRungNamesNoDriver() {
    Rung rung = new Rung("", "sonnet", "high");
    when(running.sessionCommand(worktree, LaunchMode.WORK, rung)).thenReturn("running-line");

    String line = commands.open(worktree, LaunchMode.WORK, rung);

    assertThat(line).isEqualTo("running-line");
  }
}
