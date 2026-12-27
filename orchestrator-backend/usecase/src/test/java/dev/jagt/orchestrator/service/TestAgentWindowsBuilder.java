package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionLaunchBuilder.sessionLaunch;

import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeRungProvisioning;
import java.io.IOException;
import java.nio.file.Path;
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

  public AgentWindows overRoot(SessionHostModel host, Path root, StateService state)
      throws IOException {
    return over(
        host,
        TestConfigServiceBuilder.configService().withRoot(root).build(host.roles().transcript()),
        state);
  }

  public AgentWindows over(SessionHostModel host, ConfigService config, StateService state) {
    return build(
        config,
        state,
        host.tasks(),
        host.screen(),
        sessionLaunch()
            .build(config, state, host.runtime(), new FakeRungProvisioning(), new FakeClock()));
  }
}
