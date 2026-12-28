package dev.jagt.orchestrator.task.ticket;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** One event's write as the task keeps it: waiting for a person, to be sent, or sent. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TrackerPost(TrackerEvent event, State state, TrackerWrite write) {

  /** {@code APPROVED} is sent next: by a person's approval, or by the event's post mode. */
  public enum State {
    DRAFT,
    APPROVED,
    POSTED
  }

  /** The event with what it writes: the status it moves to and the comment it adds. */
  public String reading() {
    return event.id()
        + (write.transition().isEmpty() ? "" : " moves to " + write.transition())
        + (write.comment().isEmpty() ? "" : " comments " + write.comment());
  }

  public TrackerPost withState(State changed) {
    return new TrackerPost(event, changed, write);
  }
}
