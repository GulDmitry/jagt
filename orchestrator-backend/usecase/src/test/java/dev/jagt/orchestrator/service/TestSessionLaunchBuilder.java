package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.testing.FakeHost;
import java.time.Clock;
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
      RungProvisioning provisioning,
      Clock clock) {
    return new SessionLaunch(
        config,
        state,
        runtime,
        new StartGate(_ -> null, config, FakeHost.machine(), clock),
        provisioning);
  }
}
