package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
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
      SessionLaunch launch) {
    return new AgentWindows(config, state, taskWindows, windowScreen, launch);
  }
}
