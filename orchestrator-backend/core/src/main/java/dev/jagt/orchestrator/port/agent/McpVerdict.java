package dev.jagt.orchestrator.port.agent;

import java.util.List;

/** What the agent CLI says about the MCP servers the seams name; four answers, never merged. */
public sealed interface McpVerdict {

  /** Each server a seam needs that is not connected, as {@code name (status)}. */
  record Down(List<String> servers) implements McpVerdict {

    public Down {
      servers = List.copyOf(servers);
    }
  }

  /** Every server a seam names is connected. */
  record NoneDown() implements McpVerdict {}

  /** The CLI could not say, or the read pins its own servers. */
  record Unknown() implements McpVerdict {}

  /** No seam names a server, so none is judged in advance. */
  record NoneNamed() implements McpVerdict {}
}
