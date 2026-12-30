package dev.jagt.orchestrator.protocol.read;

import dev.jagt.orchestrator.protocol.Violation;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict.Status;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** What an acceptance answer has to hold before it is acted on. */
public final class RowStatusRead {

  private static final Pattern RANGE =
      Pattern.compile(
          "(?i)^\\s*(?:criteria|criterion|ac)\\s*#?\\d+"
              + "\\s*(?:-|–|—|\\.\\.|to|through)\\s*#?\\d+");

  private RowStatusRead() {}

  /** {@code UNREAD} where the word is none of the row statuses. */
  public static Status statusOf(String word) {
    return Status.of(word).orElse(Status.UNREAD);
  }

  /**
   * Empty means the answer can be acted on. {@code criteria} is the ticket's criterion count, zero
   * where unknown; a row naming a range is refused whatever it is.
   */
  public static List<Violation> violations(AcceptanceVerdict verdict, int criteria) {
    List<Violation> violations = new ArrayList<>();
    for (AcceptanceVerdict.Row row : verdict.rows()) {
      if (row.status() == Status.UNREAD) {
        violations.add(
            new Violation(
                "status of \"" + row.criterion() + "\"", "one of met, not met, unprovable"));
      }
      if (RANGE.matcher(row.criterion()).find()) {
        violations.add(
            new Violation(
                "row \"" + row.criterion() + "\"", "one row for each criterion, never a range"));
      }
    }
    if (criteria > verdict.rows().size()) {
      violations.add(
          new Violation(
              "rows",
              "one row per criterion: the ticket has "
                  + criteria
                  + ", you answered "
                  + verdict.rows().size()));
    }
    return List.copyOf(violations);
  }

  /** The verdict an answer still malformed after its retries is: failed, naming the cause. */
  public static AcceptanceVerdict closed(AcceptanceVerdict verdict, int criteria) {
    List<Violation> malformed = violations(verdict, criteria);
    return malformed.isEmpty()
        ? verdict
        : AcceptanceVerdict.failed(
            verdict.sha(),
            "the check answered a malformed read: "
                + String.join("; ", malformed.stream().map(Violation::toString).toList()));
  }
}
