package dev.jagt.orchestrator.service.reach;

import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.reach.ShellEscapeReach;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AgentShellEscape implements ShellEscapeReach {

  private final AgentLaunch runtime;

  @Override
  public boolean ready() {
    return runtime.shellEscape().isPresent();
  }
}
