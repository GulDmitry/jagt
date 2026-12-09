package dev.jagt.orchestrator.surface.mcp.refusal;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

public final class ToolOutcomes {

  private final ObjectMapper mapper;

  public ToolOutcomes(ObjectMapper mapper) {
    this.mapper = mapper;
  }

  public ObjectNode result(String text) {
    ObjectNode result = mapper.createObjectNode();
    ObjectNode content = result.putArray("content").addObject();
    content.put("type", "text");
    content.put("text", text);
    return result;
  }

  /**
   * The category rides in the text too: a CLI may hand the model the text and drop the structured
   * half.
   */
  public JsonNode failed(ToolFailure failure, String why) {
    ObjectNode result =
        result(
            "Error ("
                + failure.wire()
                + ", "
                + (failure.retryable() ? "retryable" : "not retryable")
                + "): "
                + why);
    result.put("isError", true);
    ObjectNode structured = result.putObject("structuredContent");
    structured.put("category", failure.wire());
    structured.put("retryable", failure.retryable());
    return result;
  }
}
