package dev.jagt.orchestrator.adapter.tracker;

import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.ticket.TicketCopy;

/** How a tracker read's answer becomes the reading a port returns. */
public final class TrackerReads {

  private static final String SEAM = "tracker";

  private TrackerReads() {}

  /**
   * The facts, a refusal of the credential, or a read that failed; a read nobody got to ask is
   * unreadable.
   */
  public static <T> Billed<T> billed(Answer<T> answer) {
    return HostAnswers.billed(SEAM, answer);
  }

  /** A copy holding no text is an item that holds nothing. */
  public static Billed<TicketCopy> copied(Answer<TicketCopy> answer) {
    boolean empty = answer.facts().filter(copy -> copy.text().isEmpty()).isPresent();
    return empty
        ? new Billed<>(new Reading.Gone<>(), answer.usage(), answer.failure(), answer.refusals())
        : billed(answer);
  }
}
