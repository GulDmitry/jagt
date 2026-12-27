package dev.jagt.orchestrator.job.refine.proposal;

import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.service.log.KeptRecords;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/** Every classed item, one append-only file per class under {@code <data>/refine/classes/}. */
@Component
@RequiredArgsConstructor
public class ClassLedger {

  private final ObjectMapper mapper;
  private final Layout layout;

  /**
   * Throws {@link ClassLedgerFailed} where an entry cannot be kept; the caller keeps its cursor.
   */
  public void append(List<ClassedItem> items) {
    Path folder = folder();
    try {
      Files.createDirectories(folder);
      for (ClassedItem item : items) {
        KeptRecords.append(
                folder.resolve(item.key() + ".jsonl"), mapper.writeValueAsString(item) + "\n")
            .orThrow("cannot append to " + folder);
      }
    } catch (IOException | UncheckedIOException | JacksonException unwritten) {
      throw new ClassLedgerFailed(folder, unwritten);
    }
  }

  /** Throws {@link ClassLedgerFailed} where a class's file cannot be read. */
  public List<ClassedItem> all() {
    Path folder = folder();
    if (!Files.isDirectory(folder)) {
      return List.of();
    }
    List<ClassedItem> all = new ArrayList<>();
    try (Stream<Path> files = Files.list(folder)) {
      for (Path file : files.sorted().toList()) {
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
          if (!line.isBlank()) {
            all.add(mapper.readValue(line, ClassedItem.class));
          }
        }
      }
    } catch (IOException | JacksonException unread) {
      throw new ClassLedgerFailed(folder, unread);
    }
    return all;
  }

  /** Throws {@link ClassLedgerFailed} where the event cannot be kept. */
  public void record(ClassEvent event) {
    Path folder = eventFolder();
    try {
      Files.createDirectories(folder);
      KeptRecords.append(
              folder.resolve(event.key() + ".jsonl"), mapper.writeValueAsString(event) + "\n")
          .orThrow("cannot append to " + folder);
    } catch (IOException | UncheckedIOException | JacksonException unwritten) {
      throw new ClassLedgerFailed(folder, unwritten);
    }
  }

  /** Throws {@link ClassLedgerFailed} where an event file cannot be read. */
  public List<ClassEvent> events() {
    Path folder = eventFolder();
    if (!Files.isDirectory(folder)) {
      return List.of();
    }
    List<ClassEvent> events = new ArrayList<>();
    try (Stream<Path> files = Files.list(folder)) {
      for (Path file : files.sorted().toList()) {
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
          if (!line.isBlank()) {
            events.add(mapper.readValue(line, ClassEvent.class));
          }
        }
      }
    } catch (IOException | JacksonException unread) {
      throw new ClassLedgerFailed(folder, unread);
    }
    return events;
  }

  private Path eventFolder() {
    return layout.data().resolve("refine").resolve("events");
  }

  private Path folder() {
    return layout.data().resolve("refine").resolve("classes");
  }
}
