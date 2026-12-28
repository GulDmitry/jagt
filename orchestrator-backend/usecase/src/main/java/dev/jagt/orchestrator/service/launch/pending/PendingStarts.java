package dev.jagt.orchestrator.service.launch.pending;

import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.task.launch.LaunchRequest;
import dev.jagt.orchestrator.task.launch.PendingStart;
import dev.jagt.orchestrator.task.launch.PendingStart.Placement;
import dev.jagt.orchestrator.task.observe.Writing;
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
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

/**
 * The starts begun and not yet finished, kept in a file beside {@code state.json}. A start this
 * process still runs is no leftover: only entries it did not begin are interrupted. A start held
 * back for want of room has begun nothing: it waits, and its record ends with the start.
 */
@Service
public class PendingStarts {

  private static final Pattern PLAIN_KEY = Pattern.compile("[\\w.-]+");

  private final PendingStartFile file;
  private final Clock clock;
  private final Set<String> running = new HashSet<>();

  public PendingStarts(MarkerPaths markers, ObjectMapper mapper, Clock clock) {
    this.file = new PendingStartFile(markers, mapper);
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
    List<PendingStart> kept = new ArrayList<>(file.readToWrite());
    kept.removeIf(entry -> entry.key().equals(key));
    kept.add(new PendingStart(key, request, clock.millis(), placement, null, null));
    running.add(key);
    written(file.write(kept));
  }

  /**
   * Holds back a start that has not begun, for {@code reason}; a start already waiting keeps its
   * first time. Throws where the record cannot be read.
   */
  public synchronized void waits(
      String key, LaunchRequest request, Placement placement, String reason) {
    List<PendingStart> kept = new ArrayList<>(file.readToWrite());
    long since =
        kept.stream()
            .filter(entry -> entry.key().equals(key))
            .findFirst()
            .map(PendingStart::startedAt)
            .orElse(clock.millis());
    kept.removeIf(entry -> entry.key().equals(key));
    kept.add(new PendingStart(key, request, since, placement, reason, null));
    written(file.write(kept));
  }

  /**
   * Keeps a held start that ran late and came to nothing, as an interrupted one naming why. Answers
   * what the record says of it.
   */
  public synchronized Writing failed(PendingStart start, String cause) {
    return changeUnlessUnread(kept -> {
      kept.removeIf(entry -> entry.key().equals(start.key()));
      kept.add(start.failed(cause));
      return true;
    });
  }

  public synchronized Writing end(String key) {
    running.remove(key);
    return changeUnlessUnread(kept -> kept.removeIf(entry -> entry.key().equals(key)));
  }

  private static void written(Writing writing) {
    if (writing instanceof Writing.Unwritten unwritten) {
      throw new IllegalStateException("Cannot write the pending starts: " + unwritten.cause());
    }
  }

  private Writing changeUnlessUnread(Predicate<List<PendingStart>> change) {
    List<PendingStart> kept;
    try {
      kept = new ArrayList<>(file.readToWrite());
    } catch (IllegalStateException unread) {
      return new Writing.Unwritten(Causes.of(unread));
    }
    return change.test(kept) ? file.write(kept) : new Writing.Written();
  }

  public synchronized List<PendingStart> interrupted() {
    return file.read().stream()
        .filter(entry -> !running.contains(entry.key()) && !entry.waiting())
        .toList();
  }

  /** The starts jagt holds back, oldest first. */
  public synchronized List<PendingStart> waiting() {
    return file.read().stream()
        .filter(entry -> !running.contains(entry.key()) && entry.waiting())
        .sorted(Comparator.comparingLong(PendingStart::startedAt))
        .toList();
  }

  public synchronized Optional<PendingStart> find(String key) {
    return file.read().stream()
        .filter(entry -> !running.contains(entry.key()) && entry.key().equals(key))
        .findFirst();
  }
}
