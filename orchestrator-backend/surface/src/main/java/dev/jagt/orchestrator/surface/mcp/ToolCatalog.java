package dev.jagt.orchestrator.surface.mcp;

import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.Schema;
import dev.jagt.orchestrator.protocol.message.Message;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

final class ToolCatalog implements McpToolRegistry {

  private final ObjectMapper mapper;
  private final Map<String, ToolSpec> tools = new LinkedHashMap<>();

  ToolCatalog(ObjectMapper mapper) {
    this.mapper = mapper;
  }

  /**
   * The one place a message is read off the wire and judged, so no tool can be the one that forgot.
   */
  @Override
  public <T extends Message> void tool(
      String name,
      Audience audience,
      Effect effect,
      Function<@Nullable String, Schema> schema,
      Class<T> message,
      BiFunction<T, @Nullable String, MessageContext> context,
      MessageHandler<T> handler) {
    ToolHandler tool = MessageTool.of(mapper, name, audience, message, context, handler);
    if (tools.putIfAbsent(name, new ToolSpec(name, audience, effect, schema, tool)) != null) {
      throw new IllegalStateException("Two MCP tool groups both declare '" + name + "'");
    }
  }

  @Nullable ToolSpec find(String name) {
    return tools.get(name);
  }

  List<String> namesFor(@Nullable String callerTaskId) {
    return tools.values().stream()
        .filter(tool -> tool.audience().admits(callerTaskId))
        .map(ToolSpec::name)
        .toList();
  }

  JsonNode list(@Nullable String callerTaskId) {
    ObjectNode result = mapper.createObjectNode();
    ArrayNode list = result.putArray("tools");
    tools.values().stream()
        .filter(spec -> spec.audience().admits(callerTaskId))
        .forEach(spec -> {
          ObjectNode schema =
              (ObjectNode) mapper.readTree(spec.schemaFor().apply(callerTaskId).json());
          ObjectNode tool = list.addObject();
          tool.put("name", spec.name());
          tool.put("description", schema.path("description").asString(""));
          tool.putObject("annotations").put("readOnlyHint", spec.effect() == Effect.REPORTS);
          schema.remove("description");
          tool.set("inputSchema", schema);
        });
    return result;
  }

  record ToolSpec(
      String name,
      Audience audience,
      Effect effect,
      Function<@Nullable String, Schema> schemaFor,
      ToolHandler handler) {}
}
