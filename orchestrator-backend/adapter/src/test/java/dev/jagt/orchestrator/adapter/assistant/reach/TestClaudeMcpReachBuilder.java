package dev.jagt.orchestrator.adapter.assistant.reach;

import static dev.jagt.orchestrator.adapter.assistant.reach.TestClaudeMcpProbeBuilder.claudeMcpProbe;

import dev.jagt.orchestrator.port.agent.mcp.RequiredMcpServers;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.reach.Reach;
import java.time.Clock;
import lombok.With;

@With
public record TestClaudeMcpReachBuilder(TestClaudeMcpProbeBuilder probe) {

  public static TestClaudeMcpReachBuilder claudeMcpReach() {
    return new TestClaudeMcpReachBuilder(claudeMcpProbe());
  }

  public ClaudeMcpReach build(
      Processes processes, RequiredMcpServers required, Reach reach, Clock clock) {
    return new ClaudeMcpReach(reach, probe.build(processes, required, reach), clock);
  }
}
