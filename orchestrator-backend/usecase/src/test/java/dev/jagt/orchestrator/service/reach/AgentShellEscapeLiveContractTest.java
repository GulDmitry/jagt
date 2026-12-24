package dev.jagt.orchestrator.service.reach;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.reach.ShellEscapeReach;
import java.util.Optional;

class AgentShellEscapeLiveContractTest extends AgentShellEscapeContractTest {

  private final AgentLaunch runtime = mock(AgentLaunch.class);

  @Override
  ShellEscapeReach cliWithShellEscape() {
    when(runtime.shellEscape()).thenReturn(Optional.of("!"));
    return new AgentShellEscape(runtime);
  }

  @Override
  ShellEscapeReach cliWithoutShellEscape() {
    when(runtime.shellEscape()).thenReturn(Optional.empty());
    return new AgentShellEscape(runtime);
  }
}
