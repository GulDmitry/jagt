package dev.jagt.orchestrator.service.assistant;

import dev.jagt.orchestrator.port.agent.mcp.McpHealth;
import dev.jagt.orchestrator.port.agent.mcp.McpVerdict;
import dev.jagt.orchestrator.protocol.TicketRead;
import dev.jagt.orchestrator.protocol.read.RetryPolicy;
import dev.jagt.orchestrator.service.assistant.retry.PaidRead;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Where a ticket's facts come from: the headless assistant, following the reference into whatever
 * tracker holds it. The cost is RETURNED rather than charged, the read being what produces the key
 * the task is named by.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class TicketReader {

  private final Assistants assistants;
  private final McpHealth mcp;
  private final UsageTracker usage;
  private final RetryPolicy policy;

  /**
   * An exhausted policy answers with no usable facts: the caller's job is then to reach a human,
   * never to guess.
   */
  public Billed<TicketFacts> read(String ticketRef) {
    Billed<TicketFacts> answer =
        PaidRead.untilUsable(
            policy,
            ticketRef,
            Billed.unreadable(),
            corrections -> assistants.tracker().readTicket(ticketRef, corrections),
            facts -> TicketRead.violations(ticketRef, facts),
            TicketFacts::usable);
    if (answer.facts().filter(TicketFacts::usable).isPresent()) {
      return answer;
    }
    McpVerdict verdict = mcp.verdict();
    if (verdict.isDown()) {
      log.atError()
          .setMessage("mcp servers down")
          .addKeyValue("ref", ticketRef)
          .addKeyValue("servers", String.join(", ", verdict.servers()))
          .log();
    }
    if (answer.facts().isEmpty() && answer.failure().isBlank()) {
      return new Billed<>(
          answer.reading(), answer.usage(), mcpSentence(verdict), answer.refusals());
    }
    return answer;
  }

  private static String mcpSentence(McpVerdict verdict) {
    String fix = "; see docs/installation.md#mcp-access-comes-first";
    return switch (verdict.state()) {
      case DOWN -> "MCP server down: " + String.join(", ", verdict.servers()) + fix;
      case NONE_DOWN -> "no MCP server is down, so the tracker's tool answered nothing" + fix;
      case NONE_NAMED ->
          "no seam names an MCP server (tracker.mcpServer), so none was judged" + fix;
      case UNKNOWN -> "MCP health could not be established" + fix;
    };
  }

  public void charge(String taskId, TokenUsage usage) {
    this.usage.chargeTask(taskId, usage);
  }
}
