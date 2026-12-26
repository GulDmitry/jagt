package dev.jagt.orchestrator.port.assistant;

import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.ticket.TicketCopy;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import java.util.List;

/**
 * Reads work items given an issue KEY or a URL to one in any tracker at all. Every call is booked
 * as it returns.
 */
public interface TrackerAssistant {

  default Answer<TicketFacts> readTicket(String ticketRef) {
    return readTicket(ticketRef, List.of());
  }

  /**
   * The same read, told what was wrong with the last answer. Asking the identical question again is
   * how a retry gets the identical answer, so every correction the caller found rides with it.
   */
  Answer<TicketFacts> readTicket(String ticketRef, List<String> corrections);

  /**
   * The item's summary, description, acceptance criteria and comments, verbatim, with the tracker's
   * own marks of its last change.
   */
  Billed<TicketCopy> readTicketText(String ticketRef);

  /**
   * Lists the keys of the work items matching {@code query}, phrased by the tracker's own workflow.
   * An empty LIST means the tracker answered and nothing matched; an unreadable answer means nobody
   * got to ask.
   */
  Billed<List<String>> findCandidates(String query);

  /**
   * Applies {@code write} to the item through the tracker's own tools. Facts {@code true} mean it
   * was written; a failure sentence says why it was not; unavailable means nobody got to ask.
   */
  Answer<Boolean> write(String ticketRef, TrackerWrite write);
}
