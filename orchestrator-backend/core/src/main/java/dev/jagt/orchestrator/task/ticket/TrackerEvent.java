package dev.jagt.orchestrator.task.ticket;

import java.util.Arrays;
import java.util.List;

/** The moments of a task's life a tracker write may be configured for. */
public enum TrackerEvent {
  TAKEN("taken"),
  REQUEST_OPENED("requestOpened"),
  DEPLOYED("deployed"),
  DONE("done"),
  STOPPED("stopped");

  private final String id;

  TrackerEvent(String id) {
    this.id = id;
  }

  /** The key under {@code tracker.events} naming this event. */
  public String id() {
    return id;
  }

  public static List<String> ids() {
    return Arrays.stream(values()).map(TrackerEvent::id).toList();
  }
}
