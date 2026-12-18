package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import lombok.With;

@With
public record TestSessionLaunchBuilder() {

  public static TestSessionLaunchBuilder sessionLaunch() {
    return new TestSessionLaunchBuilder();
  }

  public SessionLaunch build(
      ConfigService config,
      StateService state,
      AgentRuntime runtime,
      RungProvisioning provisioning) {
    return new SessionLaunch(config, state, runtime, _ -> null, provisioning);
  }
}
