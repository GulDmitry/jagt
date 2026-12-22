package dev.jagt.orchestrator.flow.view;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.view.DashboardLine.Kind;
import dev.jagt.orchestrator.flow.view.DashboardLine.Line;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** The dashboard lines about a task's review request and its deploy conflict. */
final class RequestLines {

  private static final Set<TaskStatus> REQUEST_STATUSES =
      Set.of(
          TaskStatus.CI_POLLING,
          TaskStatus.REVIEWED,
          TaskStatus.APPROVED,
          TaskStatus.DEPLOYED,
          TaskStatus.REVERTED);

  private RequestLines() {}

  static Line deployConflictLine(TaskState task, @Nullable String message) {
    return new Line(
        Kind.YOURS,
        "NEEDS YOU: "
            + DashboardLine.orDefault(
                message,
                Facts.revertConflicted(task)
                    ? "revert conflict; resolve it in the revert worktree"
                    : "deploy conflict; resolve it in the deploy worktree"));
  }

  static Line requestOrNone(TaskState task, @Nullable String usableRequestLink) {
    return REQUEST_STATUSES.contains(task.standing().status())
        ? requestProblem(task, usableRequestLink)
        : Line.NONE;
  }

  static Line reviewPendingLine(
      TaskState task, @Nullable String message, @Nullable String usableRequestLink) {
    if (Facts.nothingToShip(task)) {
      return new Line(
          Kind.NOTE,
          "ANSWERED: "
              + DashboardLine.orDefault(message, "nothing to change")
              + " — no code changed; done closes the task");
    }
    return switch (task.standing().report()) {
      // The one round that leaves no highlighted button, so this line has to say whose move
      // it is.
      case NO_CHANGES ->
          new Line(
              Kind.NOTE,
              "ANSWERED: "
                  + DashboardLine.orDefault(message, "nothing to change")
                  + " — the open threads are the reviewer's to close");
      case QUESTION, PERMISSION, PLAIN, WAIT -> requestProblem(task, usableRequestLink);
    };
  }

  /**
   * A request every surface links from needs no line of its own; one nothing can link to does. Only
   * a web URL can be followed, so a stored value that is not one leaves the task with a request and
   * no way to reach it.
   */
  private static Line requestProblem(TaskState task, @Nullable String usableRequestLink) {
    if (!hasMr(task)) {
      return Line.NONE;
    }
    return usableRequestLink == null
        ? DashboardLine.problem("review request link unusable: " + task.placement().mrUrl())
        : Line.NONE;
  }

  private static boolean hasMr(TaskState task) {
    return task.placement().mrUrl() != null && !task.placement().mrUrl().isBlank();
  }
}
