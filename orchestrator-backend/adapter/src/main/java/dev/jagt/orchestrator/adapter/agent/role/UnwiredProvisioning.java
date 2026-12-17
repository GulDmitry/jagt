package dev.jagt.orchestrator.adapter.agent.role;

import dev.jagt.orchestrator.port.agent.AgentWorktree;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;

/** An agent that reaches jagt over HTTP itself and reads no config needs nothing written. */
public final class UnwiredProvisioning implements AgentProvisioning {

  @Override
  public void provisionWorktree(AgentWorktree worktree) {}
}
