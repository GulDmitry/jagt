package dev.jagt.orchestrator.stand.replay;

import dev.jagt.orchestrator.adapter.replay.RecordingLine;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.stand.StandFailure;
import dev.jagt.orchestrator.task.plan.Artifact;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

final class SnapshotLines {

  private static final ObjectMapper JSON = JsonMapper.builder().build();
  private static final String ASKED = "- asked: ";
  private static final String DECIDED = " — decided: ";

  private SnapshotLines() {}

  static boolean decisions(JsonNode snapshot) {
    return snapshot.path("file").asString("").equals(Artifact.DECISIONS.fileName());
  }

  static void answered(List<JsonNode> snapshots, List<RecordingLine> lines) {
    Map<String, Integer> seen = new HashMap<>();
    snapshots.stream()
        .filter(SnapshotLines::decisions)
        .forEach(snapshot -> addAnswers(snapshot, seen, lines));
  }

  private static void addAnswers(
      JsonNode snapshot, Map<String, Integer> seen, List<RecordingLine> lines) {
    List<String> written = snapshot.path("content").asString().lines().toList();
    written.subList(seen.getOrDefault(snapshot.path("task").asString(), 0), written.size()).stream()
        .filter(line -> line.startsWith(ASKED))
        .forEach(line -> {
          String[] parts = line.substring(ASKED.length()).split(DECIDED, 2);
          lines.add(new RecordingLine.Answered(parts[0], parts.length > 1 ? parts[1] : ""));
        });
    seen.put(snapshot.path("task").asString(), written.size());
  }

  static void judged(JsonNode snapshot, List<RecordingLine> lines) {
    JsonNode review = snapshot.path("review");
    review
        .path("reads")
        .forEach(read ->
            lines.add(
                new RecordingLine.Judged(
                    review.path("round").asLong(),
                    read.path("role").asString(""),
                    JSON.treeToValue(read.path("judgement"), Judgement.class))));
  }

  static List<JsonNode> snapshots(Path file) {
    if (!Files.isRegularFile(file)) {
      return List.of();
    }
    try {
      return Files.readAllLines(file).stream()
          .filter(line -> !line.isBlank())
          .map(JSON::readTree)
          .toList();
    } catch (IOException e) {
      throw new StandFailure("cannot read " + file, e);
    }
  }
}
