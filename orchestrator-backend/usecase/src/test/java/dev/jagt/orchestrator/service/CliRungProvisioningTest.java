package dev.jagt.orchestrator.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import dev.jagt.orchestrator.service.session.CliDrivers;
import dev.jagt.orchestrator.testing.TestCliDriverBuilder;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class CliRungProvisioningTest {

  private final AgentRuntime running = mock(AgentRuntime.class);
  private final WorktreeProvisioning worktrees = mock(WorktreeProvisioning.class);
  private final AgentProvisioning codex = mock(AgentProvisioning.class);
  private final CliRungProvisioning provisioning =
      new CliRungProvisioning(
          new CliDrivers(
              List.of(TestCliDriverBuilder.cliDriver("codex").withProvisioning(codex).build())),
          running,
          worktrees);

  @Test
  void cutsEveryWorktreeOfTheTaskForTheCliTheRungNames() {
    List<Path> all = List.of(Path.of("/w/ABC-42"), Path.of("/w/ABC-42-api"));

    provisioning.provide(new Rung("codex", "gpt", ""), all);

    verify(worktrees).ofCut(codex, all);
  }

  @Test
  void writesNothingForTheRunningCli() {
    when(running.cli()).thenReturn("claude");

    provisioning.provide(new Rung("claude", "opus", ""), List.of(Path.of("/w/ABC-42")));

    verifyNoInteractions(worktrees);
  }
}
