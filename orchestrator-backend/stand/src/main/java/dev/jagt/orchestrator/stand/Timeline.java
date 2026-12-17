package dev.jagt.orchestrator.stand;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import tools.jackson.databind.JsonNode;

public final class Timeline {

  private final TimelineLog log;
  private final LatestTask latest;
  private final RelayTally relays;
  private int masterReadsSeen;
  private String windows = "";

  public Timeline(Path file, ContextRelays relays) {
    this.log = new TimelineLog(file);
    this.relays = new RelayTally(log);
    this.latest = new LatestTask(log, relays, this.relays);
  }

  public void record(JsonNode state, JsonNode board) {
    latest.record(state, board);
  }

  public void masterReads(int total) {
    if (total > masterReadsSeen) {
      note("master read");
    }
    masterReadsSeen = total;
  }

  public void windows(String names) {
    if (!names.equals(windows)) {
      windows = names;
      note("tmux windows " + names);
    }
  }

  public boolean stalledFor(Duration quiet) {
    return log.stalledFor(quiet);
  }

  public void note(String event) {
    log.note(event);
  }

  public List<String> tail(int count) {
    return log.tail(count);
  }

  public LatestTask latest() {
    return latest;
  }

  public RelayTally relays() {
    return relays;
  }

  public record Stop(String trigger, String evidence) {}
}
