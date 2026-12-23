package dev.jagt.orchestrator.surface.mcp.tools;

import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.Schema;
import dev.jagt.orchestrator.protocol.message.Message;
import dev.jagt.orchestrator.surface.mcp.Audience;
import dev.jagt.orchestrator.surface.mcp.Effect;
import dev.jagt.orchestrator.surface.mcp.McpToolRegistry;
import dev.jagt.orchestrator.surface.mcp.MessageHandler;
import dev.jagt.orchestrator.surface.mcp.MessageTool;
import dev.jagt.orchestrator.surface.mcp.ToolHandler;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.json.JsonMapper;

public final class FakeToolRegistry implements McpToolRegistry {

  private final Map<String, ToolHandler> handlers = new HashMap<>();

  public Map<String, ToolHandler> handlers() {
    return handlers;
  }

  @Override
  public <T extends Message> void tool(
      String name,
      Audience audience,
      Effect effect,
      Function<@Nullable String, Schema> schema,
      Class<T> message,
      BiFunction<T, @Nullable String, MessageContext> context,
      MessageHandler<T> handler) {
    handlers.put(name, MessageTool.of(new JsonMapper(), name, audience, message, context, handler));
  }
}
