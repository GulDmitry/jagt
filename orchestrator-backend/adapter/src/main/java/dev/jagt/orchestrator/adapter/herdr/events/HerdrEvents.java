package dev.jagt.orchestrator.adapter.herdr.events;

import dev.jagt.orchestrator.adapter.herdr.HerdrApi;
import dev.jagt.orchestrator.job.reconcile.ReconcileOnWindowEnd;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.OneLine;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/**
 * herdr's pushed pane events for a session, each run as a reconcile at once. A subscription starts
 * by reading one snapshot, which finds what ended while none was open.
 */
@Service
@ConditionalOnProperty(name = "orchestrator.multiplexer", havingValue = "herdr")
@RequiredArgsConstructor
@Slf4j
public class HerdrEvents {

  private static final List<Map<String, String>> SUBSCRIPTIONS =
      List.of(Map.of("type", "pane.exited"), Map.of("type", "pane.closed"));
  private static final String STARTED = "subscription_started";
  private static final Set<String> ENDS = Set.of("pane_exited", "pane_closed");

  private final HerdrApi api;
  private final ObjectProvider<ReconcileOnWindowEnd> reconcile;
  private final Map<String, Set<String>> panes = new ConcurrentHashMap<>();
  private final Set<String> following = ConcurrentHashMap.newKeySet();

  /** Follows the session's events on a thread of its own, resubscribing after a lost stream. */
  @EventListener
  void follow(HerdrServerUp up) {
    String session = up.session();
    if (following.add(session)) {
      Thread.ofVirtual().start(() -> run(session));
    }
  }

  private void run(String session) {
    try {
      while (listen(session)) {
        log.atDebug().setMessage("herdr events resubscribed").addKeyValue("session", session).log();
      }
    } catch (IllegalStateException failed) {
      log.atWarn()
          .setMessage("herdr events stopped")
          .addKeyValue("session", session)
          .addKeyValue("cause", OneLine.clipped(Causes.of(failed)))
          .setCause(failed)
          .log();
    } finally {
      following.remove(session);
    }
  }

  /** One subscription until its connection closes; false where no server listens. */
  boolean listen(String session) {
    return api.listen(
        session,
        "events.subscribe",
        Map.of("subscriptions", SUBSCRIPTIONS),
        line -> read(session, line));
  }

  private boolean read(String session, JsonNode line) {
    JsonNode error = line.path("error");
    if (error.isObject()) {
      log.atInfo()
          .setMessage("herdr events lost")
          .addKeyValue("session", session)
          .addKeyValue("cause", error.path("code").asString(""))
          .log();
      return false;
    }
    if (STARTED.equals(line.path("result").path("type").asString(""))) {
      reconcile(session);
    } else if (ENDS.contains(line.path("event").asString(""))) {
      panes.getOrDefault(session, Set.of()).remove(line.path("data").path("pane_id").asString(""));
      reconcile.getObject().windowEnded(session);
    }
    return true;
  }

  private void reconcile(String session) {
    Set<String> now =
        api.call(session, "session.snapshot", Map.of())
            .path("snapshot")
            .path("panes")
            .valueStream()
            .map(pane -> pane.path("pane_id").asString(""))
            .collect(Collectors.toCollection(ConcurrentHashMap::newKeySet));
    Set<String> before = panes.put(session, now);
    if (before != null && !now.containsAll(before)) {
      reconcile.getObject().windowEnded(session);
    }
  }
}
