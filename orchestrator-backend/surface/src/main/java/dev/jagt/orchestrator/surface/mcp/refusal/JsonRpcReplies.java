package dev.jagt.orchestrator.surface.mcp.refusal;

import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

@Slf4j
public final class JsonRpcReplies {

  /** Answered on a 401, so a client minting its header anew asks again. */
  public static final int UNKNOWN_CALLER = -32_001;

  private final ObjectMapper mapper;

  public JsonRpcReplies(ObjectMapper mapper) {
    this.mapper = mapper;
  }

  public ObjectNode result(JsonNode id, JsonNode result) {
    ObjectNode response = mapper.createObjectNode();
    response.put("jsonrpc", "2.0");
    response.set("id", id);
    response.set("result", result);
    return response;
  }

  public ObjectNode error(JsonNode id, int code, String message) {
    ObjectNode response = mapper.createObjectNode();
    response.put("jsonrpc", "2.0");
    response.set("id", id);
    ObjectNode error = response.putObject("error");
    error.put("code", code);
    error.put("message", message);
    return response;
  }

  public ObjectNode unknownCaller(@Nullable JsonNode id) {
    return error(
        id == null ? mapper.nullNode() : id,
        UNKNOWN_CALLER,
        "Unknown caller: no registered task's worktree in X-Working-Directory, and no"
            + " root token");
  }

  public ObjectNode parseError(@Nullable String message) {
    return error(mapper.nullNode(), -32_700, "Parse error: " + message);
  }

  public ObjectNode methodNotFound(JsonNode id, String method) {
    return error(id, -32_601, "Method not found: " + method);
  }

  public ObjectNode internalError(JsonNode id, Exception e) {
    return error(id, -32_603, describe(e));
  }

  /** A request that failed answers an internal error; a notification answers nothing. */
  public Optional<JsonNode> failed(JsonNode message, Exception e) {
    log.atError()
        .setMessage("mcp request failed")
        .addKeyValue("method", message.path("method").asString(""))
        .addKeyValue("cause", e.toString())
        .setCause(e)
        .log();
    JsonNode id = message.get("id");
    return id == null || id.isNull() ? Optional.empty() : Optional.of(internalError(id, e));
  }

  public static String describe(Exception e) {
    return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
  }
}
