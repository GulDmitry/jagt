package dev.jagt.orchestrator.port.agent;

import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import dev.jagt.orchestrator.port.agent.role.AgentScreen;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.agent.role.AgentWords;
import java.util.Optional;

/** Every role of one CLI: a session on a rung naming it is read and written through these. */
public record CliDriver(
    AgentRuntime identity,
    AgentLaunch launch,
    AgentProvisioning provisioning,
    AgentFiles files,
    AgentScreen screen,
    AgentTranscript transcript,
    AgentWords words,
    Spend spend) {

  public SessionLog log() {
    return spend.log();
  }

  public Optional<SubscriptionUsage> usage() {
    return spend.usage();
  }

  /** What a session of this CLI costs: how its log is priced and what its subscription allows. */
  public record Spend(SessionLog log, Optional<SubscriptionUsage> usage) {}
}
