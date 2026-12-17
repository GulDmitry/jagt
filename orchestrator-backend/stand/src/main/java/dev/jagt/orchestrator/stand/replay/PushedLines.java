package dev.jagt.orchestrator.stand.replay;

import dev.jagt.orchestrator.adapter.replay.RecordingLine;
import dev.jagt.orchestrator.stand.StandShell;
import dev.jagt.orchestrator.stand.invariant.RunRecord;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongFunction;
import java.util.function.Predicate;
import tools.jackson.databind.JsonNode;

final class PushedLines {

  private static final String STATUS = "update_agent_status";

  private PushedLines() {}

  static void pushed(Path origin, String task, List<RecordingLine> lines) {
    if (!Files.isDirectory(origin)
        || !StandShell.gitSucceeds(origin, "rev-parse", "--verify", "refs/heads/" + task)) {
      return;
    }
    List<String> paths =
        StandShell.git(origin, "diff", "--name-only", RunRecord.BASE + "..." + task)
            .lines()
            .filter(path -> !path.isBlank())
            .toList();
    Map<String, String> files = new LinkedHashMap<>();
    paths.forEach(path -> files.put(path, StandShell.git(origin, "show", task + ":" + path)));
    String message = StandShell.git(origin, "log", "-1", "--format=%s", task).strip();
    before(
        lines,
        task,
        arguments -> "REVIEW_PENDING".equals(arguments.path("status").asString("")),
        turn -> new RecordingLine.Wrote(task, turn, files));
    before(
        lines,
        task,
        arguments -> !arguments.path("reviewRequestUrl").asString("").isBlank(),
        turn -> new RecordingLine.Pushed(task, turn, message, paths));
  }

  private static void before(
      List<RecordingLine> lines,
      String task,
      Predicate<JsonNode> said,
      LongFunction<RecordingLine> move) {
    for (int i = 0; i < lines.size(); i++) {
      if (lines.get(i) instanceof RecordingLine.Called called
          && reports(called, task)
          && said.test(called.arguments())) {
        lines.add(i, move.apply(called.turn()));
        return;
      }
    }
  }

  static boolean reports(RecordingLine.Called called, String task) {
    return called.task().equals(task) && STATUS.equals(called.tool());
  }
}
