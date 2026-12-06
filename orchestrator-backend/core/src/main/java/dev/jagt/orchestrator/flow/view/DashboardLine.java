package dev.jagt.orchestrator.flow.view;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * The one contextual line under a task — empty whenever the status and the next move already
 * answer, so a surface must expect nothing to render. Never the agent's own status chatter ("tests
 * green"): what it says about its progress is not what a human is owed here.
 */
public final class DashboardLine {

  private static final Set<TaskStatus> REQUEST_STATUSES =
      Set.of(
          TaskStatus.CI_POLLING,
          TaskStatus.REVIEWED,
          TaskStatus.APPROVED,
          TaskStatus.DEPLOYED,
          TaskStatus.REVERTED);

  private DashboardLine() {}

  public static Line forTask(
      TaskState task, @Nullable String usableRequestLink, @Nullable String held) {
    Line outranking = outranking(task);
    if (outranking != null) {
      return outranking;
    }
    String message = task.standing().message();
    return switch (task.standing().status()) {
      case CI_FAILED -> problem(orDefault(message, "checks failed"));
      case DEPLOY_CONFLICT -> deployConflictLine(task, message);
      case REVIEW_PENDING -> reviewPendingLine(task, message, usableRequestLink);
      case NEW, IN_PROGRESS, SHIPPING -> heldOrSilent(task, held);
      default -> requestOrNone(task, usableRequestLink);
    };
  }

  private static Line deployConflictLine(TaskState task, @Nullable String message) {
    return new Line(
        Kind.YOURS,
        "NEEDS YOU: "
            + orDefault(
                message,
                Facts.revertConflicted(task)
                    ? "revert conflict; resolve it in the revert worktree"
                    : "deploy conflict; resolve it in the deploy worktree"));
  }

  private static Line requestOrNone(TaskState task, @Nullable String usableRequestLink) {
    return REQUEST_STATUSES.contains(task.standing().status())
        ? requestProblem(task, usableRequestLink)
        : Line.NONE;
  }

  private static @Nullable Line outranking(TaskState task) {
    if (task.gate().gitStateChanged()) {
      return new Line(
          Kind.YOURS, "NEEDS YOU: " + Objects.requireNonNull(task.gate().gitTrust()).changed());
    }
    AgentReport report = task.standing().report();
    // A question OUTRANKS every other line and is reachable from every status — an agent may ask
    // without
    // moving its task.
    if (report.asks() && task.standing().status() != TaskStatus.DONE) {
      return needsInput(report, task.standing().message());
    }
    Optional<Conflict> conflict = task.currentConflict().filter(Conflict::stalled);
    if (conflict.isPresent()) {
      return new Line(
          Kind.YOURS,
          "NEEDS YOU: the "
              + (Facts.revertConflicted(task) ? "revert" : "deploy")
              + " conflict stopped moving: "
              + Objects.requireNonNull(conflict.get().told()).reason());
    }
    return null;
  }

  private static Line reviewPendingLine(
      TaskState task, @Nullable String message, @Nullable String usableRequestLink) {
    return switch (task.standing().report()) {
      // The one round that leaves no highlighted button, so this line has to say whose move
      // it is.
      case NO_CHANGES ->
          new Line(
              Kind.NOTE,
              "ANSWERED: "
                  + orDefault(message, "nothing to change")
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
        ? problem("review request link unusable: " + task.mrUrl())
        : Line.NONE;
  }

  /**
   * The status says the agent is working and the watchdog found otherwise — the one case where the
   * status itself misleads. A session that DID report is quoted whatever its status.
   */
  private static Line silence(TaskState task) {
    if (!SessionPhase.silent(task)) {
      return Line.NONE;
    }
    String because = SessionPhase.silentBecause(task);
    if (because == null || because.isBlank()) {
      because =
          task.standing().status() == TaskStatus.NEW
              ? "the agent never reported — check that the CLI started"
              : "nothing has moved in its session";
    }
    return new Line(Kind.YOURS, "NEEDS YOU: session silent: " + because);
  }

  private static Line heldOrSilent(TaskState task, @Nullable String held) {
    return held == null ? silence(task) : new Line(Kind.NOTE, "NO SESSION STARTS: " + held);
  }

  private static Line needsInput(AgentReport report, @Nullable String message) {
    String asked = orDefault(message, "the agent is waiting on you");
    return new Line(
        Kind.YOURS,
        "NEEDS INPUT: " + (report == AgentReport.PERMISSION ? "permission: " + asked : asked));
  }

  private static Line problem(String text) {
    return new Line(Kind.PROBLEM, "PROBLEM: " + text);
  }

  private static boolean hasMr(TaskState task) {
    return task.mrUrl() != null && !task.mrUrl().isBlank();
  }

  private static String orDefault(@Nullable String value, String fallback) {
    return value == null || value.isBlank() ? fallback : value;
  }

  /** What the line is, so no reader parses its words: broken, the human's move, or a plain note. */
  public enum Kind {
    NONE,
    PROBLEM,
    YOURS,
    NOTE
  }

  public record Line(Kind kind, String text) {

    static final Line NONE = new Line(Kind.NONE, "");
  }
}
