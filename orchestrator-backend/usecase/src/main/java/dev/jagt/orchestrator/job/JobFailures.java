package dev.jagt.orchestrator.job;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

@Slf4j
final class JobFailures {

  private static final Duration REPEAT_REPORT = Duration.ofHours(1);

  private final AtomicReference<@Nullable String> lastError = new AtomicReference<>();
  private final AtomicInteger repeats = new AtomicInteger();
  private volatile JobFaultBook.@Nullable Booking booking;
  private volatile long reportedAt;

  void booked(JobFaultBook.Booking booking) {
    this.booking = booking;
  }

  /** The thrown cause, else the handled one a booking holds. */
  @Nullable String cause() {
    String failed = lastError.get();
    if (failed != null) {
      return failed;
    }
    JobFaultBook.Booking held = booking;
    return held == null ? null : held.cause();
  }

  /**
   * A cause already reported is repeated at DEBUG, and at ERROR with its count once per {@link
   * #REPEAT_REPORT}: a job failing on every tick would bury the log, one line would hide it.
   */
  void fail(String id, Throwable t, long now) {
    String cause = t.toString();
    boolean reported = cause.equals(lastError.getAndSet(cause));
    if (reported) {
      repeats.incrementAndGet();
    } else {
      repeats.set(0);
      reportedAt = now;
    }
    boolean due = reported && now - reportedAt >= REPEAT_REPORT.toMillis();
    var line = reported && !due ? log.atDebug() : log.atError();
    line = line.setMessage("job failed").addKeyValue("job", id).addKeyValue("cause", cause);
    if (due) {
      line = line.addKeyValue("repeats", repeats.get());
      repeats.set(0);
      reportedAt = now;
    }
    line.log();
  }

  void recovered(String id) {
    String previous = lastError.getAndSet(null);
    if (previous != null) {
      log.atInfo()
          .setMessage("job recovered")
          .addKeyValue("job", id)
          .addKeyValue("previous", previous)
          .log();
    }
  }
}
