package dev.jagt.orchestrator.job.checker;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.port.host.layout.OlderPlacements;
import dev.jagt.orchestrator.service.log.KeptRecords;
import dev.jagt.orchestrator.service.log.ReadBounds;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.task.observe.Writing;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Collections;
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
    return Optional.ofNullable(entries().get(taskId));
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
    Map<String, Entry> kept = new LinkedHashMap<>(entries());
    Entry record = kept.get(taskId);
    if (record != null
        && record.digest().equals(digest)
        && record.ending() == AcceptanceEnding.WAITING) {
      kept.remove(taskId);
      write(kept);
    }
  }

  public synchronized void put(
      String taskId, String digest, String sha, AcceptanceEnding ending, String url) {
    Map<String, Entry> kept = new LinkedHashMap<>(entries());
    kept.remove(taskId);
    kept.put(taskId, new Entry(digest, sha, ending, clock.millis(), url));
    write(kept);
  }

  private void write(Map<String, Entry> kept) {
    Writing written =
        KeptRecords.write(
            file(),
            kept.entrySet().stream()
                .map(entry -> line(entry.getKey(), entry.getValue()))
                .collect(Collectors.joining()));
    if (written instanceof Writing.Unwritten unwritten) {
      log.atWarn()
          .setMessage("acceptance verdicts not kept")
          .addKeyValue("file", file())
          .addKeyValue("cause", unwritten.cause())
          .log();
    }
  }

  private static String line(String taskId, Entry record) {
    return String.join(
            TAB,
            taskId,
            record.digest(),
            record.sha(),
            String.valueOf(record.ending()),
            String.valueOf(record.at()),
            record.url())
        + "\n";
  }

  /** The last check of every task, oldest put first, by task id. */
  public synchronized Map<String, Entry> entries() {
    Map<String, Entry> read = new LinkedHashMap<>();
    for (String line : lines()) {
      List<String> part = List.of(line.split(TAB, -1));
      if (part.size() == FIELDS || part.size() == FIELDS + 1) {
        read.put(part.get(0), entry(part));
      }
    }
    return Collections.unmodifiableMap(read);
  }

  private static Entry entry(List<String> part) {
    return new Entry(
        part.get(1),
        part.get(2),
        AcceptanceEnding.valueOf(part.get(3)),
        Long.parseLong(part.get(4)),
        part.size() > FIELDS ? part.get(FIELDS) : "");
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

  /**
   * {@code digest} is the deploy's, {@code sha} what the check read, {@code at} when it ended,
   * {@code url} the environment it read, blank where none was named. A file written before the url
   * was kept has five fields.
   */
  public record Entry(String digest, String sha, AcceptanceEnding ending, long at, String url) {}
}
