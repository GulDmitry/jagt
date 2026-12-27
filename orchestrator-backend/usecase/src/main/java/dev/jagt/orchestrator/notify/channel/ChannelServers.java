package dev.jagt.orchestrator.notify.channel;

import dev.jagt.orchestrator.config.AssistantProperties;
import dev.jagt.orchestrator.config.declared.DeclaredServers;
import dev.jagt.orchestrator.port.agent.mcp.McpHealth;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The MCP servers a channel delivery's run can load: the pinned declaration, else the CLI's list.
 */
@Component
@RequiredArgsConstructor
public class ChannelServers {

  private final AssistantProperties assistant;
  private final McpHealth mcp;

  Reading<List<String>> names() {
    String pinned = assistant.mcpConfigFor(AssistantCallKind.CHANNEL_DELIVERY);
    return pinned.isBlank() ? mcp.servers() : DeclaredServers.of(pinned);
  }
}
