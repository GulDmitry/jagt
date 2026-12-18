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

  /** The value of {@code orchestrator.agent.cli} that selects this runtime; blank where unnamed. */
  default String cli() {
    return "";
  }

  /** The effort levels a session may ask for; EMPTY where this runtime cannot be told. */
  default List<String> efforts() {
    return List.of();
  }

  /**
   * The rungs, lowest first, a session starts on and a stopped one is moved up through unless
   * configured; EMPTY: none.
   */
  default List<Rung> tiers() {
    return List.of();
  }
}
