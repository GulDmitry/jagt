package dev.jagt.orchestrator.service.task;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Optional;

/** The name of a task's snapshot in the archive: its stamp to the second, then the task. */
public final class SnapshotName {

  private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyMMdd-HHmmss");
  private static final int STAMP_LENGTH = 13;

  private SnapshotName() {}

  public static String of(LocalDateTime at, String taskSlug) {
    return at.format(STAMP) + "-" + taskSlug;
  }

  /** Empty for a name that does not start with a stamp, such as a legacy zip. */
  public static Optional<LocalDateTime> stampOf(String name) {
    if (name.length() < STAMP_LENGTH) {
      return Optional.empty();
    }
    try {
      return Optional.of(LocalDateTime.parse(name.substring(0, STAMP_LENGTH), STAMP));
    } catch (DateTimeParseException _) {
      return Optional.empty();
    }
  }
}
