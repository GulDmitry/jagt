package dev.jagt.orchestrator.stand;

import dev.jagt.orchestrator.stand.invariant.RunRecord;
import dev.jagt.orchestrator.stand.invariant.Violation;
import dev.jagt.orchestrator.stand.replay.ReplayLog;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import tools.jackson.databind.JsonNode;

public final class RunEvidence {

  private final Path root;
  private final LiveJagt live;

  RunEvidence(Path root, LiveJagt live) {
    this.root = root;
    this.live = live;
  }

  public Path statistics() {
    return root.resolve("records").resolve("code-review.jsonl");
  }

  public String roleEnding(String task, String role) {
    for (JsonNode card : live.engine().board().tasks().path("tasks")) {
      if (card.path("id").asString().equals(task)) {
        for (JsonNode result : card.path("roleResults")) {
          if (result.path("role").asString().equals(role)) {
            return result.path("ending").asString();
          }
        }
      }
    }
    return "";
  }

  public String acceptanceReport() throws IOException {
    for (var task : live.engine().board().state().path("tasks").properties()) {
      String worktree = task.getValue().path("repos").path(0).path("worktreePath").asString("");
      if (!worktree.isEmpty()) {
        return Files.readString(Path.of(worktree).resolve("acceptance-report.md"));
      }
    }
    return "";
  }

  public RunRecord record() {
    live.engine().inspection().harvest();
    return RunRecord.read(root);
  }

  public ReplayLog replayLog() {
    return ReplayLog.read(root);
  }

  public List<Violation> violations() {
    live.engine().inspection().harvest();
    return StandBooks.at(root).violations();
  }
}
