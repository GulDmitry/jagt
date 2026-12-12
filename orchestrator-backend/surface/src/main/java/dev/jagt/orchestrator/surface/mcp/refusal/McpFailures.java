package dev.jagt.orchestrator.surface.mcp.refusal;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** A failure nobody handled answers the caller's JSON-RPC request as an internal error. */
@RestControllerAdvice(basePackages = "dev.jagt.orchestrator.surface.mcp")
@Order(Ordered.HIGHEST_PRECEDENCE)
@Slf4j
public class McpFailures {

  public static final String MESSAGE = McpFailures.class.getName() + ".message";

  private final JsonRpcReplies replies;

  public McpFailures(ObjectMapper mapper) {
    replies = new JsonRpcReplies(mapper);
  }

  @ExceptionHandler(RuntimeException.class)
  public ResponseEntity<JsonNode> unexpected(RuntimeException e, HttpServletRequest request) {
    if (!(request.getAttribute(MESSAGE) instanceof JsonNode message)) {
      log.atError()
          .setMessage("state read failed")
          .addKeyValue("cause", e.toString())
          .setCause(e)
          .log();
      return ResponseEntity.internalServerError().build();
    }
    return replies
        .failed(message, e)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.noContent().build());
  }
}
