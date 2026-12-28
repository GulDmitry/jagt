package dev.jagt.orchestrator.adapter.agent.claude;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.testing.FakeAgentRuntime;
import java.nio.file.Path;

class ClaudeAgentRuntimeFakeContractTest extends ClaudeAgentRuntimeContractTest {

  @Override
  AgentRuntime runtime() {
    return new FakeAgentRuntime(Path.of("session.jsonl"));
  }
}
