package dev.jagt.orchestrator.stand.replay;

import dev.jagt.orchestrator.adapter.replay.Recording;
import dev.jagt.orchestrator.adapter.replay.RecordingLine;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * A run's model moves, read from what jagt already wrote: turns, session calls and read answers
 * from the backend log; verdicts (a restamp of one read once) and the session's files for jagt from
 * the worktree snapshots, each placed before the first report after it was seen, less one poll. The
 * code the session pushed comes from its branch in origin.git, placed before its first hand-back
 * and its first report naming a request.
 */
public final class Recorder {

  public static final String FILE = "recording.jsonl";
  private static final ObjectMapper JSON = JsonMapper.builder().build();

  private Recorder() {}

  public static Path write(Path root, Duration poll) {
    Path file = root.resolve(FILE);
    Recording.write(file, record(root, poll));
    return file;
  }

  public static List<RecordingLine> record(Path root, Duration poll) {
    List<Timed> timed = new ArrayList<>();
    for (BackendEvents.Event event : BackendEvents.read(root)) {
      moveOf(event)
          .ifPresent(line -> timed.add(new Timed(Instant.parse(event.field("@timestamp")), line)));
    }
    List<JsonNode> snapshots = SnapshotLines.snapshots(root.resolve(WorktreeSnapshots.FILE));
    snapshots.stream()
        .filter(snapshot -> snapshot.has("content"))
        .filter(snapshot -> !SnapshotLines.decisions(snapshot))
        .forEach(snapshot -> wrote(timed, snapshot, poll));
    List<RecordingLine> lines = new ArrayList<>(timed.stream().map(Timed::line).toList());
    lines.stream()
        .filter(RecordingLine.TurnAction.class::isInstance)
        .map(line -> ((RecordingLine.TurnAction) line).task())
        .distinct()
        .toList()
        .forEach(task -> PushedLines.pushed(root.resolve("origin.git"), task, lines));
    Map<String, JsonNode> read = new LinkedHashMap<>();
    snapshots.stream()
        .filter(snapshot -> snapshot.has("review"))
        .filter(snapshot ->
            !snapshot
                .path("review")
                .path("reads")
                .equals(
                    read.put(
                        snapshot.path("task").asString(), snapshot.path("review").path("reads"))))
        .forEach(snapshot -> SnapshotLines.judged(snapshot, lines));
    SnapshotLines.answered(snapshots, lines);
    return lines;
  }

  private static Optional<RecordingLine> moveOf(BackendEvents.Event event) {
    if (event.is("turn opened")) {
      return Optional.of(
          new RecordingLine.Opened(event.field("task"), event.number("turn"), event.field("step")));
    }
    if (event.is("mcp tool called")) {
      return Optional.of(
          new RecordingLine.Called(
              event.field("task"),
              event.number("turn"),
              event.field("tool"),
              JSON.readTree(event.field("arguments"))));
    }
    if (event.is("assistant read answered")) {
      return Optional.of(
          new RecordingLine.Read(
              event.field("kind"), event.field("ref"), JSON.readTree(event.field("answer"))));
    }
    return Optional.empty();
  }

  private static void wrote(List<Timed> timed, JsonNode snapshot, Duration poll) {
    String task = snapshot.path("task").asString();
    Instant written = Instant.parse(snapshot.path("at").asString()).minus(poll);
    for (int i = 0; i < timed.size(); i++) {
      if (timed.get(i).line() instanceof RecordingLine.Called called
          && PushedLines.reports(called, task)
          && timed.get(i).at().isAfter(written)) {
        timed.add(
            i,
            new Timed(
                written,
                new RecordingLine.Wrote(
                    task,
                    called.turn(),
                    Map.of(
                        snapshot.path("file").asString(), snapshot.path("content").asString()))));
        return;
      }
    }
  }

  private record Timed(Instant at, RecordingLine line) {}
}
