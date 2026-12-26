package dev.jagt.orchestrator.port.agent.mcp;

import dev.jagt.orchestrator.task.observe.Reading;
import java.util.List;

/** What the agent CLI says about its own MCP servers, free and token-less. */
public interface McpHealth {

  /** The servers the seams name, judged; {@link McpVerdict#noneNamed()} where none is named. */
  McpVerdict verdict();

  /** As {@link #verdict()}, asking the CLI again however recently it was asked. */
  McpVerdict verdictNow();

  /** Every server the CLI lists, by name; {@code Unreadable} where it could not be established. */
  Reading<List<String>> servers();
}
