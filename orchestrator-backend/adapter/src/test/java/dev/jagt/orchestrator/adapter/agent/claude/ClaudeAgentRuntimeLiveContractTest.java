package dev.jagt.orchestrator.adapter.agent.claude;

import dev.jagt.orchestrator.port.agent.AgentRuntime;

class ClaudeAgentRuntimeLiveContractTest extends ClaudeAgentRuntimeContractTest {

  @Override
  AgentRuntime runtime() {
    return new ClaudeAgentRuntime();
  }
}
