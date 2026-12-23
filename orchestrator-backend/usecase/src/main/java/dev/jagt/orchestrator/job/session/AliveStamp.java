package dev.jagt.orchestrator.job.session;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.service.presence.DowntimeRecord;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Stamps every minute that jagt is alive, and keeps the stamp the previous process left: when jagt
 * went down. Its first run appends that stretch, down to now, to the downtimes file; so does a
 * later run that finds the stamp far older than its interval, as after a sleep.
 */
@Service
@Slf4j
public class AliveStamp implements BackgroundJob {

  private static final Duration INTERVAL = Duration.ofMinutes(1);
  private static final Duration GAP_LIMIT = INTERVAL.multipliedBy(5);

  private final MarkerPaths markers;
  private final Path file;
  private final Clock clock;
  private final long lastAliveBefore;

  public AliveStamp(MarkerPaths markers, Clock clock) {
    this.markers = markers;
    this.file = markers.alive();
    this.clock = clock;
    this.lastAliveBefore = read(file);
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
  public void run() {
    long previous = read(file);
    long now = clock.millis();
    if (lastAliveBefore > 0 && previous == lastAliveBefore) {
      noteDowntime(lastAliveBefore, now);
    } else if (previous > 0 && now - previous > GAP_LIMIT.toMillis()) {
      noteDowntime(previous, now);
    }
    try {
      Files.writeString(file, clock.instant().toString());
    } catch (IOException e) {
      log.atWarn()
          .setMessage("alive stamp not written")
          .addKeyValue("path", file)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "the next start reads jagt down since the last stamp written")
          .log();
    }
  }

  private void noteDowntime(long from, long to) {
    Path downtimes = markers.beside(DowntimeRecord.FILE);
    try {
      Files.writeString(
          downtimes,
          from + " " + to + "\n",
          StandardCharsets.UTF_8,
          StandardOpenOption.CREATE,
          StandardOpenOption.APPEND);
    } catch (IOException e) {
      log.atWarn()
          .setMessage("downtime not recorded")
          .addKeyValue("path", downtimes)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "the wait report counts this stop as time jagt was up")
          .log();
    }
  }

  private static long read(Path file) {
    if (!Files.isRegularFile(file)) {
      return 0;
    }
    try {
      return Instant.parse(Files.readString(file).strip()).toEpochMilli();
    } catch (IOException | DateTimeParseException e) {
      log.atWarn()
          .setMessage("alive stamp unread")
          .addKeyValue("path", file)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "this start reads no last alive stamp")
          .log();
      return 0;
    }
  }
}
