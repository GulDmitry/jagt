package dev.jagt.orchestrator.port.agent;

import java.util.List;

/**
 * Which agent CLI runs, selected by {@code orchestrator.agent.cli}; its roles are ports of their
 * own.
 */
@FunctionalInterface
public interface AgentRuntime {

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
