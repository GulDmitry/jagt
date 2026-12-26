package dev.jagt.orchestrator.adapter.tracker;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.reach.CredentialRejection;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Observation;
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
    Reading<T> reading;
    if (answer.facts().isPresent()) {
      reading = new Reading.Read<>(answer.facts().get());
    } else if (CredentialRejection.in(answer.failure())) {
      reading = new Reading.Refused<>(SEAM);
    } else {
      reading = new Reading.Unreadable<>(Observation.Cause.FAILED);
    }
    return new Billed<>(reading, answer.usage(), answer.failure(), answer.refusals());
  }

  /** A copy holding no text is an item that holds nothing. */
  public static Billed<TicketCopy> copied(Answer<TicketCopy> answer) {
    boolean empty = answer.facts().filter(copy -> copy.text().isEmpty()).isPresent();
    return empty
        ? new Billed<>(new Reading.Gone<>(), answer.usage(), answer.failure(), answer.refusals())
        : billed(answer);
  }
}
