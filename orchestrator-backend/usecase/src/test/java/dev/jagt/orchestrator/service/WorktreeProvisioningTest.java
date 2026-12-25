package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.testing.TestSessionRolesBuilder.sessionRoles;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.declared.RunProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.agent.AgentWorktree;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import dev.jagt.orchestrator.port.host.HostMachine;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class WorktreeProvisioningTest {

  private final OrchestratorPaths paths = mock(OrchestratorPaths.class);
  private final ConfigService configService = mock(ConfigService.class);
  private final HostMachine host = mock(HostMachine.class);

  @Test
  void writesTheOtherCliSettingsInTheFirstWorktreeOfTheCut() {
    when(paths.root()).thenReturn(Path.of("/orch"));
    when(configService.load()).thenReturn(ConfigFile.defaults());
    when(host.home()).thenReturn(Path.of("/h/me"));
    when(host.temp()).thenReturn(Path.of("/tmp"));
    AgentProvisioning target = mock(AgentProvisioning.class);
    ArgumentCaptor<AgentWorktree> written = ArgumentCaptor.forClass(AgentWorktree.class);

    new WorktreeProvisioning(
            sessionRoles().running(),
            paths,
            configService,
            host,
            new RunProperties(List.of("Bash(gh pr create:*)"), null, null, null))
        .ofCut(target, List.of(Path.of("/wt"), Path.of("/wt-api")));

    verify(target).provisionWorktree(written.capture());
    assertThat(written.getValue().path()).isEqualTo(Path.of("/wt"));
    assertThat(written.getValue().allowedTools()).containsExactly("Bash(gh pr create:*)");
  }
}
