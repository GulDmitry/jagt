package dev.jagt.orchestrator.flow.view;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.session.Silence;
import dev.jagt.orchestrator.task.ClosedTable;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.plan.PartRun;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * The one contextual line under a task — empty whenever the status and the next move already
 * answer, so a surface must expect nothing to render. Never the agent's own status chatter ("tests
 * green"): what it says about its progress is not what a human is owed here.
 */
public final class DashboardLine {

  private static final StatusLine HELD = (task, _, _, held) -> heldOrSilent(task, held);

  private static final StatusLine REQUEST =
      (task, _, link, _) -> RequestLines.requestOrNone(task, link);

  private static final Map<TaskStatus, StatusLine> LINES =
      ClosedTable.over(
          TaskStatus.class,
          Map.ofEntries(
              Map.entry(
                  TaskStatus.CI_FAILED,
                  (_, message, _, _) -> problem(orDefault(message, "checks failed"))),
              Map.entry(
                  TaskStatus.DEPLOY_CONFLICT,
                  (task, message, _, _) -> RequestLines.deployConflictLine(task, message)),
              Map.entry(
                  TaskStatus.REVIEW_PENDING,
                  (task, message, link, _) -> RequestLines.reviewPendingLine(task, message, link)),
              Map.entry(TaskStatus.NEW, HELD),
              Map.entry(TaskStatus.IN_PROGRESS, HELD),
              Map.entry(TaskStatus.SHIPPING, HELD),
              Map.entry(TaskStatus.PLAN_PENDING, REQUEST),
              Map.entry(TaskStatus.VERIFYING, REQUEST),
              Map.entry(TaskStatus.CI_POLLING, REQUEST),
              Map.entry(TaskStatus.REVIEWED, REQUEST),
              Map.entry(TaskStatus.APPROVED, REQUEST),
              Map.entry(TaskStatus.DEPLOYED, REQUEST),
              Map.entry(TaskStatus.REVERTED, REQUEST),
              Map.entry(TaskStatus.DONE, REQUEST)));

  private DashboardLine() {}

  public static Line forTask(
      TaskState task,
      @Nullable String usableRequestLink,
      @Nullable String held,
      @Nullable String waitsOn) {
    Line outranking = outranking(task);
    if (outranking != null) {
      return outranking;
    }
    if (waitsOn != null) {
      return new Line(Kind.NOTE, "WAITS ON " + waitsOn);
    }
    return ClosedTable.row(LINES, task.standing().status())
        .of(task, task.standing().message(), usableRequestLink, held);
  }

  /** Whether the line reads NEEDS INPUT: a question stands on a task still open. */
  static boolean asking(TaskState task) {
    return !task.gate().gitStateChanged()
        && task.standing().report().asks()
        && task.standing().status() != TaskStatus.DONE;
  }

  private static @Nullable Line outranking(TaskState task) {
    if (task.gate().gitStateChanged()) {
      return new Line(
          Kind.YOURS, "NEEDS YOU: " + Objects.requireNonNull(task.gate().gitTrust()).changed());
    }
    // A question OUTRANKS every other line and is reachable from every status — an agent may ask
    // without
    // moving its task.
    if (asking(task)) {
      return needsInput(task.standing().report(), task.standing().message());
    }
    Optional<PartRun> asking =
        task.gate().parts().stream().filter(part -> part.asks() != null).findFirst();
    if (asking.isPresent()) {
      return new Line(Kind.YOURS, "NEEDS INPUT: " + asking.get().asks());
    }
    Optional<Conflict> conflict =
        task.work().currentConflict(task.standing()).filter(Conflict::stalled);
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

  /**
   * The status says the agent is working and the watchdog found otherwise — the one case where the
   * status itself misleads. A session that DID report is quoted whatever its status.
   */
  private static Line silence(TaskState task) {
    if (!Silence.silent(task)) {
      return Line.NONE;
    }
    String because = Silence.silentBecause(task);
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

  static Line problem(String text) {
    return new Line(Kind.PROBLEM, "PROBLEM: " + text);
  }

  static String orDefault(@Nullable String value, String fallback) {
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

  @FunctionalInterface
  private interface StatusLine {

    Line of(TaskState task, @Nullable String message, @Nullable String link, @Nullable String held);
  }
}
