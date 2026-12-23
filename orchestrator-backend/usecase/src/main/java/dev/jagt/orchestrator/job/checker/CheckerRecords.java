package dev.jagt.orchestrator.job.checker;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.port.host.layout.OlderPlacements;
import dev.jagt.orchestrator.service.log.ReadBounds;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.task.text.AtomicFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * What each task's last check by one checker ended in, kept beside {@code state.json}: one check
 * per deploy, across a restart.
 */
@Slf4j
@RequiredArgsConstructor
public class CheckerRecords {

  private static final int FIELDS = 5;
  private static final String TAB = "\t";

  private final MarkerPaths markers;
  private final OlderPlacements older;
  private final Clock clock;
  private final String role;

  public synchronized Optional<Entry> latest(String taskId) {
    return Optional.ofNullable(all().get(taskId));
  }

  /**
   * True where this deploy's check ended or waits on its environment, and is not one to make again
   * yet.
   */
  public boolean settled(String taskId, String digest) {
    return latest(taskId).filter(record -> record.digest().equals(digest)).isPresent();
  }

  /** The environment answered: the waiting check is no longer held and runs again. */
  public synchronized void released(String taskId, String digest) {
    Map<String, Entry> kept = all();
    Entry record = kept.get(taskId);
    if (record != null
        && record.digest().equals(digest)
        && record.ending() == AcceptanceEnding.WAITING) {
      kept.remove(taskId);
      write(kept);
    }
  }

  public synchronized void put(String taskId, String digest, String sha, AcceptanceEnding ending) {
    Map<String, Entry> kept = all();
    kept.remove(taskId);
    kept.put(taskId, new Entry(digest, sha, ending, clock.millis()));
    write(kept);
  }

  private void write(Map<String, Entry> kept) {
    try {
      AtomicFiles.write(
          file(),
          kept.entrySet().stream()
              .map(entry ->
                  entry.getKey()
                      + TAB
                      + entry.getValue().digest()
                      + TAB
                      + entry.getValue().sha()
                      + TAB
                      + entry.getValue().ending()
                      + TAB
                      + entry.getValue().at()
                      + "\n")
              .collect(Collectors.joining()));
    } catch (IOException unwritten) {
      log.atWarn()
          .setMessage("acceptance verdicts not kept")
          .addKeyValue("file", file())
          .addKeyValue("cause", unwritten.toString())
          .log();
    }
  }

  private Map<String, Entry> all() {
    Map<String, Entry> read = new LinkedHashMap<>();
    for (String line : lines()) {
      String[] part = line.split(TAB, 0);
      if (part.length == FIELDS) {
        read.put(part[0], entry(part[1], part[2], part[3], part[4]));
      }
    }
    return read;
  }

  private static Entry entry(String first, String second, String ending, String at) {
    return new Entry(first, second, AcceptanceEnding.valueOf(ending), Long.parseLong(at));
  }

  private Path file() {
    return markers.beside(role + "-verdicts");
  }

  private Path legacy() {
    return Checkers.ACCEPTANCE.equals(role) ? older.legacyQaVerdicts() : file();
  }

  private List<String> lines() {
    try {
      Path kept = Files.isRegularFile(file()) ? file() : legacy();
      return Files.isRegularFile(kept) ? ReadBounds.recordLines(kept) : List.of();
    } catch (IOException unread) {
      log.atWarn()
          .setMessage("acceptance verdicts unread")
          .addKeyValue("file", file())
          .addKeyValue("cause", unread.toString())
          .log();
      return List.of();
    }
  }

  /** {@code digest} is the deploy's, {@code sha} what the check read, {@code at} when it ended. */
  public record Entry(String digest, String sha, AcceptanceEnding ending, long at) {}
}
