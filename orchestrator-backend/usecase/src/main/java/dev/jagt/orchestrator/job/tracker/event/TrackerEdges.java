package dev.jagt.orchestrator.job.tracker.event;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.ticket.TrackerEvent;
import java.util.EnumSet;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Which events a task's move from one state to the next reached; a state that stands reaches none.
 */
final class TrackerEdges {

  private TrackerEdges() {}

  /** {@code before} is null for a task that did not exist. */
  static Set<TrackerEvent> reached(@Nullable TaskState before, TaskState after) {
    Set<TrackerEvent> reached = EnumSet.noneOf(TrackerEvent.class);
    if (before == null) {
      reached.add(TrackerEvent.TAKEN);
      return reached;
    }
    if (!hasRequest(before) && hasRequest(after)) {
      reached.add(TrackerEvent.REQUEST_OPENED);
    }
    if (!before.standing().status().deployed() && after.standing().status().deployed()) {
      reached.add(TrackerEvent.DEPLOYED);
    }
    if (before.work().stop() == null && after.work().stop() != null) {
      reached.add(TrackerEvent.STOPPED);
    }
    return reached;
  }

  /** A task that began its work and is no longer in the state was finished. */
  static boolean finished(TaskState before) {
    return !before.standing().status().starting();
  }

  private static boolean hasRequest(TaskState task) {
    String url = task.placement().mrUrl();
    return url != null && !url.isBlank();
  }
}
