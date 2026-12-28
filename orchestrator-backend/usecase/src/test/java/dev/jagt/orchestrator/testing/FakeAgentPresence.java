package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.task.observe.Reading;

public final class FakeAgentPresence implements AgentPresence {

  @Override
  public Reading<Boolean> agentLive(String taskId) {
    return new Reading.Read<>(true);
  }
}
