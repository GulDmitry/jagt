package dev.jagt.orchestrator.port.agent;

import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import dev.jagt.orchestrator.port.agent.role.AgentScreen;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.agent.role.AgentWords;
import java.util.List;

/** One implementation per agent CLI, selected by {@code orchestrator.agent.cli}. */
public interface AgentRuntime
    extends AgentLaunch, AgentProvisioning, AgentFiles, AgentScreen, AgentTranscript, AgentWords {

  String displayName();

  /**
   * The model names a session may ask for, a closed list of aliases; EMPTY where this runtime
   * cannot be told.
   */
  default List<String> models() {
    return List.of();
  }

  /**
   * The models, lowest first, a stopped session is moved up through unless configured; EMPTY: none.
   */
  default List<String> tiers() {
    return List.of();
  }
}
