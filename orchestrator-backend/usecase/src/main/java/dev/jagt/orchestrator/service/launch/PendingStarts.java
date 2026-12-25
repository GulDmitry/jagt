package dev.jagt.orchestrator.service.launch;

import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.task.launch.LaunchRequest;
import dev.jagt.orchestrator.task.launch.PendingStart;
import dev.jagt.orchestrator.task.launch.PendingStart.Placement;
import dev.jagt.orchestrator.task.text.AtomicFiles;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * The starts begun and not yet finished, kept in a file beside {@code state.json}. A start this
 * process still runs is no leftover: only entries it did not begin are interrupted. A start held
 * back for want of room has begun nothing: it waits, and its record ends with the start.
 */
@Service
@Slf4j
public class PendingStarts {

  private static final Pattern PLAIN_KEY = Pattern.compile("[\\w.-]+");
  private static final TypeReference<List<PendingStart>> ENTRIES = new TypeReference<>() {};

  private final MarkerPaths markers;
  private final ObjectMapper mapper;
  private final Clock clock;
  private final Set<String> running = new HashSet<>();
  private boolean reported;

  public PendingStarts(MarkerPaths markers, ObjectMapper mapper, Clock clock) {
    this.markers = markers;
    this.mapper = mapper;
    this.clock = clock;
  }

  public String keyFor(LaunchRequest request) {
    String ref = request.ref();
    return ref != null && PLAIN_KEY.matcher(ref).matches()
        ? ref
        : "start-" + UUID.randomUUID().toString().substring(0, 8);
  }

  /** Throws where the record cannot be read: a write over it would lose the starts it holds. */
  public synchronized void begin(String key, LaunchRequest request, Placement placement) {
    List<PendingStart> kept = new ArrayList<>(readToWrite());
    kept.removeIf(entry -> entry.key().equals(key));
    kept.add(new PendingStart(key, request, clock.millis(), placement, null, null));
    running.add(key);
    write(kept);
  }

  /**
   * Holds back a start that has not begun, for {@code reason}; a start already waiting keeps its
   * first time. Throws where the record cannot be read.
   */
  public synchronized void waits(
      String key, LaunchRequest request, Placement placement, String reason) {
    List<PendingStart> kept = new ArrayList<>(readToWrite());
    long since =
        kept.stream()
            .filter(entry -> entry.key().equals(key))
            .findFirst()
            .map(PendingStart::startedAt)
            .orElse(clock.millis());
    kept.removeIf(entry -> entry.key().equals(key));
    kept.add(new PendingStart(key, request, since, placement, reason, null));
    write(kept);
  }

  /** Keeps a held start that ran late and came to nothing, as an interrupted one naming why. */
  public synchronized void failed(PendingStart start, String cause) {
    changeUnlessUnread(
        start.key(),
        kept -> {
          kept.removeIf(entry -> entry.key().equals(start.key()));
          kept.add(start.failed(cause));
          return true;
        });
  }

  public synchronized void end(String key) {
    running.remove(key);
    changeUnlessUnread(key, kept -> kept.removeIf(entry -> entry.key().equals(key)));
  }

  private void changeUnlessUnread(String key, Predicate<List<PendingStart>> change) {
    List<PendingStart> kept;
    try {
      kept = new ArrayList<>(readToWrite());
    } catch (IllegalStateException unread) {
      log.atWarn()
          .setMessage("pending starts not written")
          .addKeyValue("key", key)
          .addKeyValue("cause", Causes.of(unread))
          .addKeyValue("effect", "the file stays as it is")
          .log();
      return;
    }
    if (change.test(kept)) {
      write(kept);
    }
  }

  public synchronized List<PendingStart> interrupted() {
    return read().stream()
        .filter(entry -> !running.contains(entry.key()) && !entry.waiting())
        .toList();
  }

  /** The starts jagt holds back, oldest first. */
  public synchronized List<PendingStart> waiting() {
    return read().stream()
        .filter(entry -> !running.contains(entry.key()) && entry.waiting())
        .sorted(Comparator.comparingLong(PendingStart::startedAt))
        .toList();
  }

  public synchronized Optional<PendingStart> find(String key) {
    return read().stream()
        .filter(entry -> !running.contains(entry.key()) && entry.key().equals(key))
        .findFirst();
  }

  private List<PendingStart> read() {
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

  private List<PendingStart> readToWrite() {
    try {
      return load();
    } catch (IOException | JacksonException unread) {
      throw new IllegalStateException(
          "Cannot read " + markers.pendingStarts() + ", so it is not written over", unread);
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

  private void write(List<PendingStart> entries) {
    Path file = markers.pendingStarts();
    try {
      if (entries.isEmpty()) {
        Files.deleteIfExists(file);
      } else {
        AtomicFiles.write(file, mapper.writeValueAsBytes(entries));
      }
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot write " + file, e);
    }
  }
}
