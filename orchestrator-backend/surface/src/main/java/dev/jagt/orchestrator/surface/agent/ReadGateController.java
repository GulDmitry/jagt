package dev.jagt.orchestrator.surface.agent;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import dev.jagt.orchestrator.port.agent.ToolGateEnvelope;
import dev.jagt.orchestrator.service.gate.ReadGate;
import dev.jagt.orchestrator.service.gate.ReadScopes;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Fails closed, unlike a session's gate: a read runs only while jagt does, so no answer means
 * nothing runs.
 */
@RestController
@RequiredArgsConstructor
public class ReadGateController {

  private static final String ANSWER_NOW =
      "You have read enough. Make no more tool calls; answer now from what you have read.";

  private final ReadScopes scopes;
  private final ToolGateEnvelope envelope;

  @PostMapping(value = "/api/agent/read/{fence}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Map<String, Object>> gate(
      @PathVariable String fence, @RequestBody(required = false) @Nullable ToolCall call) {
    if (call != null) {
      scopes.hear(fence, call.toolName(), call.toolInput());
    }
    Optional<String> refusal =
        call == null
            ? Optional.of("jagt refuses a call it cannot read.")
            : scopes
                .ask(fence)
                .map(
                    scope -> ReadGate.refusal(scope, call.toolName(), call.toolInput(), call.cwd()))
                .orElse(Optional.of("jagt refuses a call it holds no read for."));
    refusal.ifPresent(_ -> scopes.refuse(fence));
    if (refusal.isEmpty() && scopes.answerNow(fence)) {
      return ResponseEntity.ok(envelope.advice(ANSWER_NOW));
    }
    return refusal
        .map(reason -> ResponseEntity.ok(envelope.denial(reason)))
        .orElseGet(() -> ResponseEntity.noContent().build());
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record ToolCall(
      @JsonProperty("tool_name") String toolName,
      @JsonProperty("tool_input") Map<String, Object> toolInput,
      @JsonProperty("cwd") String cwd) {}
}
