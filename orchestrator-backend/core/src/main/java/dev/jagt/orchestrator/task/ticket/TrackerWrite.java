package dev.jagt.orchestrator.task.ticket;

/**
 * What a tracker is asked to change on one item: the status to move it to and the comment to add,
 * each blank where nothing is written.
 */
public record TrackerWrite(String transition, String comment) {

  public static final TrackerWrite NONE = new TrackerWrite("", "");

  public TrackerWrite {
    transition = transition.strip();
    comment = comment.strip();
  }

  public boolean isEmpty() {
    return transition.isEmpty() && comment.isEmpty();
  }

  /** The comment with {@code {ticket}}, {@code {link}} and {@code {reason}} filled in. */
  public TrackerWrite rendered(String ticket, String link, String reason) {
    return new TrackerWrite(
        transition,
        comment.replace("{ticket}", ticket).replace("{link}", link).replace("{reason}", reason));
  }
}
