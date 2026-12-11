package dev.jagt.orchestrator.stand;

import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

public final class LatestTask {

  private final TimelineLog log;
  private final ContextRelays relays;
  private final RelayTally tally;
  private final Map<String, String> lastSeen = new HashMap<>();
  private String lastStatus = "none";
  private String lastOwner = "none";
  private String lastReport = "";
  private Timeline.@Nullable Stop stop;

  LatestTask(TimelineLog log, ContextRelays relays, RelayTally tally) {
    this.log = log;
    this.relays = relays;
    this.tally = tally;
  }

  void record(JsonNode state, JsonNode board) {
    Map<String, String> owners = new HashMap<>();
    board
        .path("tasks")
        .forEach(task -> owners.put(task.path("id").asString(), task.path("owner").asString()));
    state
        .path("tasks")
        .properties()
        .forEach(task -> record(task.getKey(), task.getValue(), owners));
  }

  private void record(String id, JsonNode task, Map<String, String> owners) {
    JsonNode found = task.path("stop");
    if (found.isObject()) {
      stopped(id, found);
    }
    lastStatus = task.path("status").asString();
    lastReport = task.path("report").asString("");
    lastOwner = owners.getOrDefault(id, "?");
    relays.changed(id, task).ifPresent(steps -> tally.relayed(id, steps));
    String entry =
        id
            + " "
            + lastStatus
            + " owner="
            + lastOwner
            + " "
            + task.path("message").asString("").replaceAll("\\s+", " ").strip();
    if (!entry.equals(lastSeen.put(id, entry))) {
      log.append(StandClock.now().truncatedTo(ChronoUnit.SECONDS) + " " + entry);
    }
  }

  public boolean statusIs(String status) {
    return lastStatus.equals(status);
  }

  public boolean ownerIs(String owner) {
    return lastOwner.equals(owner);
  }

  public String lastStatus() {
    return lastStatus;
  }

  public String lastReport() {
    return lastReport;
  }

  public String lastOwner() {
    return lastOwner;
  }

  public Optional<Timeline.Stop> stop() {
    return Optional.ofNullable(stop);
  }

  private void stopped(String id, JsonNode found) {
    Timeline.Stop seen =
        new Timeline.Stop(found.path("trigger").asString(), found.path("evidence").asString());
    if (!seen.equals(stop)) {
      stop = seen;
      log.note("task " + id + " stopped, human needed: " + seen.trigger() + ": " + seen.evidence());
    }
  }
}
