package dev.jagt.orchestrator.task.ticket;

import java.util.List;
import lombok.With;

/**
 * The facts a launch needs about a work item. {@code exists=false} means the TRACKER says there is
 * no such item; a read that failed carries no facts at all, and no caller may merge the two. {@code
 * key} is read back from the item and never parsed out of a URL — it becomes a branch and a
 * directory name. {@code trackerStatus} and {@code assignee} are what an intake trigger fires on,
 * read back off the item itself rather than trusted from whatever listed it. {@code type} is the
 * tracker's own issue type, empty where the tracker has none.
 */
@With
public record TicketFacts(
    boolean exists,
    String key,
    String title,
    String trackerProject,
    List<String> labels,
    String url,
    Tracked tracked) {

  public TicketFacts {
    labels = labels == null ? List.of() : List.copyOf(labels);
  }

  /**
   * An item nothing is known about yet: every caller starts here and names only the facts it holds.
   */
  public static TicketFacts defaults() {
    return new TicketFacts(false, "", "", "", List.of(), "", new Tracked("", "", ""));
  }

  public String trackerStatus() {
    return tracked.status();
  }

  public String assignee() {
    return tracked.assignee();
  }

  public String type() {
    return tracked.type();
  }

  public TicketFacts withTrackerStatus(String status) {
    return withTracked(new Tracked(status, tracked.assignee(), tracked.type()));
  }

  public TicketFacts withAssignee(String assignee) {
    return withTracked(new Tracked(tracked.status(), assignee, tracked.type()));
  }

  public TicketFacts withType(String type) {
    return withTracked(new Tracked(tracked.status(), tracked.assignee(), type));
  }

  /**
   * Whether the read came back with everything an item that EXISTS must have. An {@code
   * exists=true} missing any of key, title or url is a non-answer in a shape a schema accepts, so a
   * caller decides on this and never on {@link #exists} alone.
   */
  public boolean usable() {
    return exists && notBlank(key) && notBlank(title) && notBlank(url);
  }

  private static boolean notBlank(String value) {
    return value != null && !value.isBlank();
  }

  /** What the tracker itself says of the item, apart from where it sits. */
  public record Tracked(String status, String assignee, String type) {}
}
