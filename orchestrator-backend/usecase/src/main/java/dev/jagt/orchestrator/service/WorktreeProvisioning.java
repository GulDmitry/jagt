package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.agent.AgentWorktree;
import dev.jagt.orchestrator.port.agent.Sandbox;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.service.session.AgentRoles;
import dev.jagt.orchestrator.task.repo.NewRepo;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Writes the agent runtime's settings into a worktree: its sandbox and its allowed tools. */
@Component
@RequiredArgsConstructor
class WorktreeProvisioning {

  private final AgentRoles agent;
  private final OrchestratorPaths paths;
  private final ConfigService configService;
  private final HostMachine host;

  /**
   * A step a ship instruction asks for, such as opening the request, is not left to a classifier's
   * guess.
   */
  @Value("${orchestrator.agent-allowed-tools:}")
  private final List<String> agentAllowedTools;

  void ofRepos(Path worktreePath, List<NewRepo> repos) {
    provision(
        worktreePath,
        WorktreeSandbox.of(
            configService.load().agent().sandboxOrDefault(), repos, host.home(), host.temp()));
  }

  void ofScratch(Path folder) {
    provision(
        folder,
        WorktreeSandbox.scratch(
            configService.load().agent().sandboxOrDefault(), folder, host.home(), host.temp()));
  }

  private void provision(Path worktreePath, Sandbox sandbox) {
    agent
        .provisioning()
        .provisionWorktree(
            AgentWorktree.of(worktreePath, paths.root())
                .withAllowedTools(agentAllowedTools)
                .withSandbox(sandbox));
  }
}
