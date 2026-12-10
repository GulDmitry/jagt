package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.session.AgentRoles;
import lombok.With;

@With
public record TestAgentWindowsBuilder() {

  public static TestAgentWindowsBuilder agentWindows() {
    return new TestAgentWindowsBuilder();
  }

  public AgentWindows build(
      ConfigService config,
      StateService state,
      TaskWindows taskWindows,
      WindowScreen windowScreen,
      AgentRuntime runtime,
      AgentRoles roles) {
    return new AgentWindows(
        config,
        state,
        taskWindows,
        windowScreen,
        roles,
        new SessionLaunch(config, state, runtime, _ -> null));
  }
}
