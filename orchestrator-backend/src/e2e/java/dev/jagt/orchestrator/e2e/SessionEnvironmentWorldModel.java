package dev.jagt.orchestrator.e2e;

import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.adapter.host.SystemHost;
import dev.jagt.orchestrator.adapter.terminal.SessionEnvironment;
import dev.jagt.orchestrator.adapter.worktree.NoWorktreeContainers;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.service.StateService;
import java.nio.file.Path;
import lombok.Getter;

@Getter
public final class SessionEnvironmentWorldModel {

  private final SessionEnvironment environment;

  SessionEnvironmentWorldModel(Path root) {
    environment =
        new SessionEnvironment(
            new OrchestratorPaths(
                OrchestratorProperties.defaults().withRoot(root.toString()), new SystemHost()),
            new NoWorktreeContainers(),
            new SystemHost(),
            mock(StateService.class));
  }
}
