package dev.jagt.orchestrator.adapter.herdr;

import dev.jagt.orchestrator.port.terminal.ReadScope;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/**
 * What herdr says about a session's windows; inside {@link #once} each session is listed once and
 * shared. A window is a tab labelled with its name, shown through that tab's first pane.
 */
@Service
@ConditionalOnProperty(name = "orchestrator.multiplexer", havingValue = "herdr")
@RequiredArgsConstructor
public class HerdrReads implements ReadScope {

  private static final long START_WINDOW_MS = 10_000;

  private final HerdrApi api;
  private final HerdrListing listing;
  private final Clock clock;
  private final AtomicLong generation = new AtomicLong();
  private final ScopedValue<TickReads> tick = ScopedValue.newInstance();
  private final Map<String, Seen> seen = new ConcurrentHashMap<>();
  private final Map<String, Long> opened = new ConcurrentHashMap<>();

  @Override
  public void once(Runnable reads) {
    if (tick.isBound()) {
      reads.run();
      return;
    }
    ScopedValue.where(tick, new TickReads()).run(reads);
  }

  /** A window opened, closed or pressed, on any thread, outdates what a tick has read. */
  public void changed() {
    generation.incrementAndGet();
  }

  /** A session or server that is not there lists no windows; any other failure is unknown. */
  public List<Window> windows(String session) {
    if (!tick.isBound()) {
      return listing.windows(session);
    }
    TickReads scoped = tick.get();
    long current = generation.get();
    if (scoped.listedAt != current) {
      scoped.windows.clear();
      scoped.failures.clear();
      scoped.listedAt = current;
    }
    WindowsUnreadable failed = scoped.failures.get(session);
    if (failed != null) {
      throw failed;
    }
    List<Window> listed = scoped.windows.get(session);
    if (listed == null) {
      try {
        listed = listing.windows(session);
      } catch (WindowsUnreadable unreadable) {
        scoped.failures.put(session, unreadable);
        throw unreadable;
      }
      scoped.windows.put(session, listed);
    }
    return listed;
  }

  /** A window jagt just typed its line into is starting until its line shows. */
  public void started(Window window) {
    opened.put(window.paneId(), clock.millis());
  }

  public boolean starting(Window window) {
    Long at = opened.get(window.paneId());
    return at != null && clock.millis() - at < START_WINDOW_MS;
  }

  /** What jagt kept of a window that ended. */
  public void forget(String session, String name, String paneId) {
    seen.remove(session + "/" + name);
    opened.remove(paneId);
  }

  /** What herdr knows of the processes in a pane: its shell and what runs in the foreground. */
  public JsonNode processInfo(String session, Window window) {
    return api.call(session, "pane.process_info", Map.of("pane_id", window.paneId()))
        .path("process_info");
  }

  /**
   * Epoch millis jagt last saw the window's screen change; herdr reports none, so a screen met for
   * the first time counts from then. Empty once the pane is gone.
   */
  public Optional<Long> activityMillis(String session, Window window) {
    Optional<String> read =
        api.ifPaneThere(() ->
            api.call(session, "pane.read", Map.of("pane_id", window.paneId(), "source", "visible"))
                .path("read")
                .path("text")
                .asString(""));
    if (read.isEmpty()) {
      forget(session, window.name(), window.paneId());
      return Optional.empty();
    }
    String screen = read.get();
    return Optional.of(
        seen.compute(
                session + "/" + window.name(),
                (_, old) ->
                    old != null && old.screen().equals(screen)
                        ? old
                        : new Seen(screen, clock.millis()))
            .sinceMillis());
  }

  public record Window(String tabId, String paneId, String name, boolean focused) {}

  private record Seen(String screen, long sinceMillis) {}

  private static final class TickReads {
    private long listedAt = -1;
    private final Map<String, List<Window>> windows = new HashMap<>();
    private final Map<String, WindowsUnreadable> failures = new HashMap<>();
  }
}
