package dev.jagt.orchestrator.port.agent.mcp;

import java.util.List;

/**
 * What the agent CLI says about the MCP servers the seams name; four answers, never merged.
 *
 * @param servers each server a seam needs that is not connected, as {@code name (status)}; empty
 *     unless {@code state} is {@code DOWN}
 */
public record McpVerdict(State state, List<String> servers) {

  public enum State {
    DOWN,
    /** Every server a seam names is connected. */
    NONE_DOWN,
    /** The CLI could not say, or the read pins its own servers. */
    UNKNOWN,
    /** No seam names a server, so none is judged in advance. */
    NONE_NAMED
  }

  public McpVerdict {
    servers = List.copyOf(servers);
  }

  public static McpVerdict down(List<String> servers) {
    return new McpVerdict(State.DOWN, servers);
  }

  public static McpVerdict noneDown() {
    return new McpVerdict(State.NONE_DOWN, List.of());
  }

  public static McpVerdict unknown() {
    return new McpVerdict(State.UNKNOWN, List.of());
  }

  public static McpVerdict noneNamed() {
    return new McpVerdict(State.NONE_NAMED, List.of());
  }

  public boolean isDown() {
    return state == State.DOWN;
  }
}
