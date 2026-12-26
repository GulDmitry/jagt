package dev.jagt.orchestrator.adapter.assistant;

import dev.jagt.orchestrator.adapter.replay.RecordedReads;
import dev.jagt.orchestrator.adapter.tracker.TrackerReads;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.TrackerAssistant;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.ticket.TicketCopy;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

@Component
@ConditionalOnProperty(name = "orchestrator.agent.cli", havingValue = "replay")
@RequiredArgsConstructor
@Slf4j
public class ReplayTrackerAssistant implements TrackerAssistant {

  private final RecordedReads reads;

  @Override
  public Billed<TicketFacts> readTicket(String ticketRef, List<String> corrections) {
    return TrackerReads.billed(
        answer(AssistantCallKind.TICKET_READ, ticketRef)
            .map(HeadlessClaudeTrackerAssistant::ticket));
  }

  @Override
  public Billed<TicketCopy> readTicketText(String ticketRef) {
    return TrackerReads.copied(
        answer(AssistantCallKind.TICKET_TEXT, ticketRef).map(HeadlessClaudeTrackerAssistant::copy));
  }

  @Override
  public Billed<List<String>> findCandidates(String query) {
    return TrackerReads.billed(
        answer(AssistantCallKind.INTAKE, query).map(HeadlessClaudeTrackerAssistant::keys));
  }

  @Override
  public Answer<Boolean> write(String ticketRef, TrackerWrite write) {
    log.atDebug()
        .setMessage("tracker write skipped")
        .addKeyValue("ref", ticketRef)
        .addKeyValue("cause", "replay holds no writes")
        .log();
    return Answer.unavailable();
  }

  private Answer<JsonNode> answer(AssistantCallKind kind, String ref) {
    Optional<JsonNode> said = reads.answer(kind.name(), ref);
    return said.isEmpty()
        ? Answer.unavailable()
        : HeadlessClaude.reported(new Answer<>(said, TokenUsage.NONE), ref);
  }
}
