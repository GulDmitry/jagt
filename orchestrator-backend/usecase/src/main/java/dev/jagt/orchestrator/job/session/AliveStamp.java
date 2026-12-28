package dev.jagt.orchestrator.job.session;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.service.presence.DowntimeRecord;
import java.time.Clock;
import java.time.Duration;
import org.springframework.stereotype.Service;

/**
 * Stamps every minute that jagt is alive, and keeps the stamp the previous process left: when jagt
 * went down. Its first run appends that stretch, down to now, to the downtimes file; so does a
 * later run that finds the stamp far older than its interval, as after a sleep.
 */
@Service
public class AliveStamp implements BackgroundJob {

  private static final Duration INTERVAL = DowntimeRecord.STAMP_INTERVAL;

  private final AliveFile file;
  private final Clock clock;
  private final long lastAliveBefore;

  public AliveStamp(AliveFile file, Clock clock) {
    this.file = file;
    this.clock = clock;
    this.lastAliveBefore = file.read();
  }

  @Override
  public String id() {
    return "alive-stamp";
  }

  @Override
  public String describe() {
    return "stamp that jagt is alive, so the next start knows when it went down";
  }

  @Override
  public Duration every() {
    return INTERVAL;
  }

  /**
   * Epoch millis of the last stamp before this process started; 0 where none was left or it could
   * not be read.
   */
  public long lastAliveBefore() {
    return lastAliveBefore;
  }

  @Override
  public JobOutcome run() {
    long previous = file.read();
    long now = clock.millis();
    try {
      noteDowntime(previous, now);
    } finally {
      file.stamp(clock.instant());
    }
    return JobOutcome.ran();
  }

  private void noteDowntime(long previous, long now) {
    if (lastAliveBefore > 0 && previous == lastAliveBefore) {
      file.appendDowntime(lastAliveBefore, now);
    } else if (previous > 0 && now - previous > DowntimeRecord.GAP_LIMIT.toMillis()) {
      file.appendDowntime(previous, now);
    }
  }
}
