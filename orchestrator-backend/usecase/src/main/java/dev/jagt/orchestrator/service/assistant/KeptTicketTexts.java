package dev.jagt.orchestrator.service.assistant;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.log.KeptRecords;
import dev.jagt.orchestrator.task.ticket.TicketCopy;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** The ticket text kept per task beside `state.json`, and when its ticket was last read. */
@Component
@RequiredArgsConstructor
@Slf4j
public class KeptTicketTexts {

  private final OrchestratorPaths paths;
  private final Map<String, Long> reads = new ConcurrentHashMap<>();

  public void markRead(String taskId, long asOf) {
    reads.put(taskId, asOf);
  }

  public boolean readSince(String taskId, long since) {
    return Math.max(reads.getOrDefault(taskId, -1L), keptAt(taskId)) >= since;
  }

  private long keptAt(String taskId) {
    try {
      Path file = file(taskId);
      return Files.isRegularFile(file) ? Files.getLastModifiedTime(file).toMillis() : -1L;
    } catch (IOException e) {
      log.atWarn()
          .setMessage("ticket text age read failed")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", Causes.of(e))
          .addKeyValue("effect", "the ticket is read again")
          .log();
      return -1L;
    }
  }

  /**
   * An unchanged ticket, by its fingerprint, keeps its text: a model's copy is never byte-stable.
   */
  public void keep(String taskId, TicketCopy copy) {
    try {
      Path file = file(taskId);
      Files.createDirectories(file.getParent());
      String text = unchanged(taskId, copy) ? of(taskId).orElse(copy.text()) : copy.text();
      KeptRecords.write(file, text.getBytes(StandardCharsets.UTF_8))
          .orThrow("cannot write the ticket text of " + taskId);
      KeptRecords.write(
              fingerprintFile(taskId), copy.fingerprint().getBytes(StandardCharsets.UTF_8))
          .orThrow("cannot write the ticket fingerprint of " + taskId);
    } catch (IOException | UncheckedIOException e) {
      log.atWarn()
          .setMessage("ticket text keep failed")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", Causes.of(e))
          .log();
    }
  }

  private boolean unchanged(String taskId, TicketCopy copy) throws IOException {
    Path kept = fingerprintFile(taskId);
    return !copy.fingerprint().isEmpty()
        && Files.isRegularFile(kept)
        && Files.readString(kept, StandardCharsets.UTF_8).equals(copy.fingerprint());
  }

  private Path fingerprintFile(String taskId) {
    return file(taskId).resolveSibling("ticket-text.fingerprint");
  }

  public Optional<String> of(String taskId) {
    try {
      Path file = file(taskId);
      return Files.isRegularFile(file)
          ? Optional.of(Files.readString(file, StandardCharsets.UTF_8))
          : Optional.empty();
    } catch (IOException e) {
      log.atWarn()
          .setMessage("ticket text read failed")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", Causes.of(e))
          .log();
      return Optional.empty();
    }
  }

  public void forget(String taskId) {
    reads.remove(taskId);
    try {
      Files.deleteIfExists(file(taskId));
      Files.deleteIfExists(fingerprintFile(taskId));
    } catch (IOException e) {
      log.atWarn()
          .setMessage("ticket text forget failed")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", Causes.of(e))
          .addKeyValue("effect", "a later task on this ticket reads the old text")
          .log();
    }
  }

  private Path file(String taskId) {
    return paths.ticketText(taskId);
  }
}
