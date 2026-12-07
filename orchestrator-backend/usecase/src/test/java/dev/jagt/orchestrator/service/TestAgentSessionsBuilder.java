package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.service.session.SessionHosting;
import lombok.With;

@With
public record TestAgentSessionsBuilder() {

  public static TestAgentSessionsBuilder agentSessions() {
    return new TestAgentSessionsBuilder();
  }

  public AgentSessions build(StateService state, SessionHosting hosting, AgentWindows windows) {
    return new AgentSessions(
        state, hosting, new FlowRules(new TaskChart(Composition.builtIn())), windows);
  }
}
