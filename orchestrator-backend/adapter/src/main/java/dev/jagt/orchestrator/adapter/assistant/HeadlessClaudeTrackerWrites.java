package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.assistant.HeadlessClaude.DATA_RULE;

import dev.jagt.orchestrator.port.TrackerWorkflow;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.protocol.read.TrackerWritten;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** The tracker assistant's one call that writes, through the connector the tracker names. */
@Component
@ConditionalOnExpression(HeadlessClaude.NOT_REPLAYED)
@RequiredArgsConstructor
@Slf4j
class HeadlessClaudeTrackerWrites {

  private final HeadlessClaude claude;
  private final ConfigService configService;
  private final TrackerWorkflow workflow;

  Answer<Boolean> write(String ticketRef, TrackerWrite write) {
    String server = configService.load().tracker().mcpServerOrBlank();
    String blocked = blocked(server, ticketRef, write);
    if (!blocked.isEmpty()) {
      log.atWarn()
          .setMessage("tracker write skipped")
          .addKeyValue("ref", String.valueOf(ticketRef))
          .addKeyValue("cause", blocked)
          .addKeyValue("effect", "nothing written")
          .log();
      return Answer.unavailable();
    }
    String prompt =
        "<role>You change one work item in whichever tracker holds it.</role>\n"
            + "<task>"
            + workflow.writeRequest(ticketRef, write)
            + "</task>\n"
            + "<rules>Do exactly that and nothing else: no other field, no other item, nothing"
            + " deleted. Answer ok=true only when the tracker confirmed every change asked for."
            + " Otherwise answer ok=false and failure=<one line naming what stopped you, and"
            + " which tool or server it was>."
            + DATA_RULE
            + "</rules>\n"
            + "Respond directly, no preamble.";
    return written(
        claude.read(
            prompt,
            TrackerWritten.SCHEMA.json(),
            ticketRef,
            AssistantCallKind.TRACKER_WRITE,
            HeadlessClaude.TIMEOUT,
            TrackerWriteFence.allowedOf(server)));
  }

  private static String blocked(String server, String ticketRef, TrackerWrite write) {
    if (server.isEmpty()) {
      return "mcp server blank";
    }
    if (ticketRef == null || ticketRef.isBlank()) {
      return "ref blank";
    }
    return write.isEmpty() ? "write empty" : "";
  }

  private static Answer<Boolean> written(Answer<JsonNode> said) {
    if (said.facts().map(n -> n.path("ok").asBoolean(false)).orElse(false)) {
      return said.map(_ -> true);
    }
    return new Answer<>(
        Optional.empty(), said.usage(), unwritten(said), said.refusals(), said.reach());
  }

  private static String unwritten(Answer<JsonNode> said) {
    if (!said.failure().isBlank()) {
      return said.failure();
    }
    return said.facts().isPresent()
        ? "the tracker did not confirm the write"
        : "the call gave no answer, so the write may or may not have landed";
  }
}
