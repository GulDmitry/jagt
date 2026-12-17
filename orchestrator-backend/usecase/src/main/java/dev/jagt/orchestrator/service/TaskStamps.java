package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import org.jspecify.annotations.Nullable;

/**
 * Names the asker on a step that was just taken. The only layer that sees both the step and {@link
 * OriginContext}.
 */
final class TaskStamps {

  private TaskStamps() {}

  static TaskState stamped(@Nullable TaskState before, TaskState after) {
    if (after.standing().history().isEmpty() || !tookStep(before, after)) {
      return after;
    }
    ActionOrigin origin = OriginContext.current();
    String why = OriginContext.why();
    String role = OriginContext.checker();
    TaskState byOrigin =
        origin == null ? after : after.withStanding(s -> s.withLastChangeOrigin(origin));
    TaskState byRole =
        role == null ? byOrigin : byOrigin.withStanding(s -> s.withLastChangeRole(role));
    return why == null ? byRole : byRole.withStanding(s -> s.withLastChangeWhy(why));
  }

  private static boolean tookStep(@Nullable TaskState before, TaskState after) {
    if (before == null) {
      return true;
    }
    if (before.standing().history().isEmpty()) {
      // A task written before history existed has its status reconstructed on the next write. That
      // is not a step anyone just took, so a keep-alive must not sign it.
      return after.standing().history().size() > 1;
    }
    return !before.standing().history().getLast().equals(after.standing().history().getLast());
  }
}
