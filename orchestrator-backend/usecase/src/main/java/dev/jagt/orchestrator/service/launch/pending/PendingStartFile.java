package dev.jagt.orchestrator.service.launch.pending;

import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.service.log.KeptRecords;
import dev.jagt.orchestrator.task.launch.PendingStart;
import dev.jagt.orchestrator.task.observe.Writing;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/** The record of pending starts beside {@code state.json}: read, read for a write, written. */
@Slf4j
final class PendingStartFile {

  private static final TypeReference<List<PendingStart>> ENTRIES = new TypeReference<>() {};

  private final MarkerPaths markers;
  private final ObjectMapper mapper;
  private boolean reported;

  PendingStartFile(MarkerPaths markers, ObjectMapper mapper) {
    this.markers = markers;
    this.mapper = mapper;
  }

  List<PendingStart> read() {
    try {
      return load();
    } catch (IOException | JacksonException unread) {
      log.atWarn()
          .setMessage("pending starts unread")
          .addKeyValue("file", markers.pendingStarts())
          .addKeyValue("cause", unread.toString())
          .addKeyValue("effect", "no interrupted start is listed")
          .log();
      return List.of();
    }
  }

  /** Throws where the record cannot be read: a write over it would lose the starts it holds. */
  List<PendingStart> readToWrite() {
    try {
      return load();
    } catch (IOException | JacksonException unread) {
      throw new IllegalStateException(
          "Cannot read " + markers.pendingStarts() + ", so it is not written over", unread);
    }
  }

  Writing write(List<PendingStart> entries) {
    Path file = markers.pendingStarts();
    try {
      if (entries.isEmpty()) {
        Files.deleteIfExists(file);
        return new Writing.Written();
      }
      return KeptRecords.write(file, mapper.writeValueAsBytes(entries));
    } catch (IOException | JacksonException unwritable) {
      return new Writing.Unwritten(unwritable.toString());
    }
  }

  private List<PendingStart> load() throws IOException {
    Path file = markers.pendingStarts();
    if (!Files.exists(file)) {
      reported = true;
      return List.of();
    }
    List<PendingStart> entries = mapper.readValue(Files.readString(file), ENTRIES);
    reportOnce(entries);
    return entries;
  }

  private void reportOnce(List<PendingStart> entries) {
    if (reported) {
      return;
    }
    reported = true;
    for (PendingStart start : entries.stream().filter(entry -> !entry.waiting()).toList()) {
      log.atWarn()
          .setMessage("task start interrupted")
          .addKeyValue("key", start.key())
          .addKeyValue("cause", "the server stopped before the start finished")
          .addKeyValue("effect", "the board's head keeps it for resume or discard")
          .log();
    }
  }
}
