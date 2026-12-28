package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.config.declared.RunProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.agent.AgentWorktree;
import dev.jagt.orchestrator.port.agent.Sandbox;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.service.session.AgentRoles;
import dev.jagt.orchestrator.task.repo.NewRepo;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Writes the agent runtime's settings into a worktree: its sandbox and its allowed tools. */
@Component
@RequiredArgsConstructor
class WorktreeProvisioning {

  private final AgentRoles agent;
  private final OrchestratorPaths paths;
  private final ConfigService configService;
  private final HostMachine host;

  private final RunProperties run;

  void ofRepos(Path worktreePath, List<NewRepo> repos) {
    provision(
        worktreePath,
        WorktreeSandbox.of(
            configService.load().agent().sandboxOrDefault(),
            repos,
            host.home(),
            host.temp(),
            host.toolStateDirs()));
  }

  void ofScratch(Path folder) {
    provision(
        folder,
        WorktreeSandbox.scratch(
            configService.load().agent().sandboxOrDefault(),
            folder,
            host.home(),
            host.temp(),
            host.toolStateDirs()));
  }

  /** What another CLI needs in the first worktree, writing in all of them. */
  void ofCut(AgentProvisioning target, List<Path> worktrees) {
    provision(
        target,
        worktrees.getFirst(),
        WorktreeSandbox.cut(
            configService.load().agent().sandboxOrDefault(),
            worktrees,
            host.home(),
            host.temp(),
            host.toolStateDirs()));
  }

  /**
   * A step a ship instruction asks for, such as opening the request, is not left to a classifier's
   * guess.
   */
  private List<String> allowedTools() {
    return run.agentAllowedTools() == null ? List.of() : run.agentAllowedTools();
  }

  private void provision(Path worktreePath, Sandbox sandbox) {
    provision(agent.provisioning(), worktreePath, sandbox);
  }

  private void provision(AgentProvisioning target, Path worktreePath, Sandbox sandbox) {
    target.provisionWorktree(
        AgentWorktree.of(worktreePath, paths.root())
            .withAllowedTools(allowedTools())
            .withSandbox(sandbox));
  }
}
