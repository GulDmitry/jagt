package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.service.session.AgentRoles;
import lombok.With;

@With
public record TestAgentSessionsBuilder() {

  public static TestAgentSessionsBuilder agentSessions() {
    return new TestAgentSessionsBuilder();
  }

  public AgentSessions build(
      StateService state,
      TaskWindows taskWindows,
      AgentRuntime runtime,
      AgentRoles roles,
      AgentWindows windows) {
    return new AgentSessions(
        state,
        taskWindows,
        runtime,
        roles,
        new FlowRules(new TaskChart(Composition.builtIn())),
        windows);
  }
}
