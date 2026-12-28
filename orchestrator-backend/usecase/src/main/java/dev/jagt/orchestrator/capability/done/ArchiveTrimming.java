package dev.jagt.orchestrator.capability.done;

import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.ArchiveConfig;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.task.SnapshotName;
import dev.jagt.orchestrator.task.launch.TaskName;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Holds `archive/` to its byte budget, the oldest entry first, and spares a snapshot younger than
 * `archive.retentionDays`. Where both cannot hold, the snapshot stays: the failure is logged and
 * marks the board's head until a read finds the budget met.
 */
@Component
@Slf4j
public class ArchiveTrimming {

  private static final String LEGACY_ZIP_PREFIX = "archive-";
  private static final String DRIVER = "archive";
  private static final String HOST = "retention";

  private final Path store;
  private final Clock clock;
  private final ConfigService config;
  private final Reach reach;

  public ArchiveTrimming(Layout layout, Clock clock, ConfigService config, Reach reach) {
    this.store = layout.archive();
    this.clock = clock;
    this.config = config;
    this.reach = reach;
  }

  /** The directory a task's next snapshot goes into, named to the second. */
  public Path snapshotFor(String taskId) {
    return store.resolve(SnapshotName.of(LocalDateTime.now(clock), TaskName.slug(taskId)));
  }

  /** {@code newest} is the snapshot just written: it is never dropped. */
  public void trim(Path newest) {
    try {
      ArchiveConfig archive = config.load().archive();
      long budget = archive.maxBytesOrDefault();
      List<Path> entries = entriesOldestFirst();
      long total = totalBytes(entries);
      for (Path entry : entries) {
        if (total <= budget || entry.equals(newest)) {
          break;
        }
        if (retained(entry, archive)) {
          continue;
        }
        total -= bytes(entry);
        deleteTree(entry);
        log.atInfo()
            .setMessage("finished artifacts dropped")
            .addKeyValue("entry", entry.getFileName())
            .addKeyValue("budget", budget)
            .log();
      }
      if (unmet()) {
        lose(budget);
      }
    } catch (IOException | IllegalStateException | UncheckedIOException e) {
      log.atWarn()
          .setMessage("finished artifacts not trimmed")
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "the store stays past its budget until the next done")
          .log();
    }
  }

  private void lose(long budget) {
    log.atError()
        .setMessage("archive bound unmet")
        .addKeyValue("cause", "archive.retentionDays holds snapshots past archive.maxMegabytes")
        .addKeyValue("limit", budget)
        .addKeyValue("effect", "every snapshot inside its retention stays")
        .addKeyValue("fix", "archive.maxMegabytes")
        .log();
    reach.marked(
        new ReachLost(
            DRIVER,
            HOST,
            List.of(),
            "archive.retentionDays holds snapshots past archive.maxMegabytes"),
        this::unmet);
  }

  private boolean unmet() {
    try {
      ArchiveConfig archive = config.load().archive();
      List<Path> entries = entriesOldestFirst();
      return totalBytes(entries) > archive.maxBytesOrDefault()
          && entries.stream()
              .limit(Math.max(0, entries.size() - 1))
              .anyMatch(entry -> retained(entry, archive));
    } catch (IOException | IllegalStateException | UncheckedIOException unread) {
      log.atWarn()
          .setMessage("archive limit unread")
          .addKeyValue("cause", Causes.of(unread))
          .addKeyValue("effect", "no trim is owed")
          .log();
      return false;
    }
  }

  private boolean retained(Path entry, ArchiveConfig archive) {
    return archive.retains()
        && SnapshotName.stampOf(entry.getFileName().toString())
            .filter(stamp ->
                stamp.plusDays(archive.retentionDaysOrZero()).isAfter(LocalDateTime.now(clock)))
            .isPresent();
  }

  private List<Path> entriesOldestFirst() throws IOException {
    try (Stream<Path> stored = Files.list(store)) {
      return stored
          .sorted(
              Comparator.comparing((Path entry) -> !isLegacyZip(entry))
                  .thenComparing(Path::getFileName))
          .toList();
    }
  }

  private static boolean isLegacyZip(Path entry) {
    return entry.getFileName().toString().startsWith(LEGACY_ZIP_PREFIX);
  }

  private static long totalBytes(List<Path> entries) throws IOException {
    long total = 0;
    for (Path entry : entries) {
      total += bytes(entry);
    }
    return total;
  }

  private static long bytes(Path root) throws IOException {
    try (Stream<Path> walk = Files.walk(root)) {
      long total = 0;
      for (Path file : walk.filter(Files::isRegularFile).toList()) {
        total += Files.size(file);
      }
      return total;
    }
  }

  private static void deleteTree(Path root) throws IOException {
    List<Path> paths;
    try (Stream<Path> walk = Files.walk(root)) {
      paths = walk.sorted(Comparator.reverseOrder()).toList();
    }
    for (Path path : paths) {
      Files.deleteIfExists(path);
    }
  }
}
