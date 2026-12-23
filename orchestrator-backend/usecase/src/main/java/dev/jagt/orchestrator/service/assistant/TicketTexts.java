package dev.jagt.orchestrator.service.assistant;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.ticket.TicketCopy;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Each task's ticket as last read, kept beside `state.json`: the model's copy is not byte-stable,
 * so it is read once per stint, never inside one.
 */
@Component
@RequiredArgsConstructor
public class TicketTexts {

  private final Assistants assistants;
  private final UsageTracker usage;
  private final KeptTicketTexts kept;

  /** A failed read is booked too: asking again every tick is paid for every tick. */
  public void read(String taskId, String ticketRef, long asOf) {
    Answer<TicketCopy> answer = assistants.tracker().readTicketText(ticketRef);
    usage.chargeTask(taskId, answer.usage());
    kept.markRead(taskId, asOf);
    answer.facts().ifPresent(copy -> kept.keep(taskId, copy));
  }

  public boolean readSince(String taskId, long since) {
    return kept.readSince(taskId, since);
  }

  public Optional<String> of(String taskId) {
    return kept.of(taskId);
  }
}
