package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.service.session.CliDrivers;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** A rung naming a CLI other than the running one finds its worktree written for that CLI. */
@Component
@RequiredArgsConstructor
class CliRungProvisioning implements RungProvisioning {

  private final CliDrivers drivers;
  private final AgentRuntime runtime;
  private final WorktreeProvisioning provisioning;

  @Override
  public void provide(Rung rung, List<Path> worktrees) {
    if (rung.cli().isEmpty() || rung.cli().equals(runtime.cli())) {
      return;
    }
    drivers.of(rung.cli()).ifPresent(d -> provisioning.ofCut(d.provisioning(), worktrees));
  }
}
