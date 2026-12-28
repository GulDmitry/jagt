package dev.jagt.orchestrator.surface.mcp;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.Schema;
import dev.jagt.orchestrator.protocol.message.Message;
import dev.jagt.orchestrator.surface.mcp.refusal.JsonRpcReplies;
import dev.jagt.orchestrator.surface.mcp.refusal.ToolFailure;
import dev.jagt.orchestrator.surface.mcp.refusal.ToolFailures;
import dev.jagt.orchestrator.surface.mcp.refusal.ToolOutcomes;
import dev.jagt.orchestrator.task.turn.Turn;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.slf4j.event.Level;
import org.slf4j.spi.LoggingEventBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

@Slf4j
final class ToolCatalog implements McpToolRegistry {

  private final ObjectMapper mapper;
  private final ToolOutcomes outcomes;
  private final Map<String, ToolSpec> tools = new LinkedHashMap<>();

  ToolCatalog(ObjectMapper mapper) {
    this.mapper = mapper;
    outcomes = new ToolOutcomes(mapper);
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

  // a tool is a plug-in: a failure its handler throws is answered as the tool's failure
  JsonNode call(JsonNode message, @Nullable String callerTaskId, Turn turn) {
    String name = message.path("params").path("name").asString("");
    JsonNode args = message.path("params").path("arguments");
    ToolSpec spec = tools.get(name);
    if (spec == null) {
      return outcomes.failed(
          ToolFailure.VALIDATION,
          "Unknown tool: " + name + ". Yours: " + String.join(", ", namesFor(callerTaskId)));
    }
    if (callerTaskId != null) {
      log.atDebug()
          .setMessage("mcp tool called")
          .addKeyValue("task", callerTaskId)
          .addKeyValue("tool", name)
          .addKeyValue("turn", turn.id())
          .addKeyValue("step", turn.step())
          .addKeyValue("arguments", args.toString())
          .log();
    }
    try {
      return outcomes.result(spec.handler().call(args, callerTaskId));
    } catch (Refusal e) {
      // A refused message is the caller's mistake, already answered on the wire, not a fault of
      // jagt's.
      return toolFailed(name, e, log.atInfo());
    } catch (IllegalArgumentException
        | IllegalStateException
        | UncheckedIOException
        | JacksonException e) {
      return toolFailed(
          name,
          e,
          log.atLevel(ToolFailures.of(e) == ToolFailure.VALIDATION ? Level.INFO : Level.WARN));
    }
  }

  private JsonNode toolFailed(String name, Exception e, LoggingEventBuilder event) {
    ToolFailure failure = ToolFailures.of(e);
    event
        .setMessage("mcp tool failed")
        .addKeyValue("tool", name)
        .addKeyValue("note", failure.wire())
        .addKeyValue("cause", e.toString())
        .log();
    return outcomes.failed(failure, JsonRpcReplies.describe(e));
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
