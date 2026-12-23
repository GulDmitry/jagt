package dev.jagt.orchestrator.port.agent.mcp;

import java.util.List;

/** The servers jagt cannot work without, derived from the configured seams and never kept apart. */
@FunctionalInterface
public interface RequiredMcpServers {

  /** Every non-blank {@code mcpServer} of a configured seam; empty where none is named. */
  List<RequiredMcpServer> all();
}
