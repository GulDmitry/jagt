package dev.jagt.orchestrator.service.presence;

import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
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

  private final Path file;

  public DowntimeRecord(MarkerPaths markers) {
    file = markers.beside(FILE);
  }

  /** Milliseconds of {@code from} to {@code to} that fall in a recorded stretch; 0 where none. */
  public long overlap(long from, long to) {
    return stretches().stream()
        .mapToLong(stretch -> Math.max(0, Math.min(stretch[1], to) - Math.max(stretch[0], from)))
        .sum();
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
