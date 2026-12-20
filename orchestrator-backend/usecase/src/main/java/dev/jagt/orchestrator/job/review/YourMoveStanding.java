package dev.jagt.orchestrator.job.review;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** What a task's move last showed the human and when they were told of it. */
record YourMoveStanding(Optional<String> yours, Instant since, boolean told, Instant toldAt) {

  static YourMoveStanding of(
      @Nullable YourMoveStanding before, Optional<String> yours, Instant now) {
    return before != null && before.yours().equals(yours)
        ? before
        : new YourMoveStanding(yours, now, before == null || yours.isEmpty(), now);
  }

  boolean settled(Instant now, Duration settle) {
    return !told && !now.isBefore(since.plus(settle));
  }

  boolean waiting(Instant now, Duration remind) {
    return told && !now.isBefore(toldAt.plus(remind));
  }
}
