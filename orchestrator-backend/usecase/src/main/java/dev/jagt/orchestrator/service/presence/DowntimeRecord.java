package dev.jagt.orchestrator.service.presence;

import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * The stretches jagt was not running, one {@code from to} line of epoch millis each, as a stop or a
 * sleep left them. A clock that counts quiet time asks here how much of its span to leave out.
 */
@Component
@Slf4j
public class DowntimeRecord {

  /** The file's name beside the state file, where {@code AliveStamp} appends. */
  public static final String FILE = "downtimes";

  /** How often {@code AliveStamp} stamps. */
  public static final Duration STAMP_INTERVAL = Duration.ofMinutes(1);

  /** A gap between two stamps past this is a downtime. */
  public static final Duration GAP_LIMIT = STAMP_INTERVAL.multipliedBy(5);

  private final Path file;
  private final Path alive;
  private final Clock clock;

  public DowntimeRecord(MarkerPaths markers, Clock clock) {
    file = markers.beside(FILE);
    alive = markers.alive();
    this.clock = clock;
  }

  /**
   * Milliseconds of {@code from} to {@code to} that fall in a recorded stretch, or in the open gap
   * since the last alive stamp when that gap is past {@link #GAP_LIMIT}; 0 where none.
   */
  public long overlap(long from, long to) {
    List<long[]> all = new ArrayList<>(stretches());
    openGap().ifPresent(all::add);
    return all.stream()
        .mapToLong(stretch -> Math.max(0, Math.min(stretch[1], to) - Math.max(stretch[0], from)))
        .sum();
  }

  private Optional<long[]> openGap() {
    if (!Files.isRegularFile(alive)) {
      return Optional.empty();
    }
    long now = clock.millis();
    try {
      long stamp = Instant.parse(Files.readString(alive).strip()).toEpochMilli();
      return now - stamp > GAP_LIMIT.toMillis()
          ? Optional.of(new long[] {stamp, now})
          : Optional.empty();
    } catch (IOException | DateTimeParseException e) {
      log.atWarn()
          .setMessage("alive stamp unread")
          .addKeyValue("path", alive)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "the gap since the last stamp is not left out of a silence")
          .log();
      return Optional.empty();
    }
  }

  private List<long[]> stretches() {
    if (!Files.isRegularFile(file)) {
      return List.of();
    }
    try {
      return Files.readAllLines(file, StandardCharsets.UTF_8).stream()
          .map(line -> line.strip().split(" "))
          .filter(parts -> parts.length == 2)
          .map(parts -> new long[] {Long.parseLong(parts[0]), Long.parseLong(parts[1])})
          .toList();
    } catch (IOException | NumberFormatException e) {
      log.atWarn()
          .setMessage("downtimes unread")
          .addKeyValue("path", file)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "no downtime is left out of a silence or a stall")
          .log();
      return List.of();
    }
  }
}
