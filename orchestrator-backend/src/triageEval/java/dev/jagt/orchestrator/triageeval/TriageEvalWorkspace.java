package dev.jagt.orchestrator.triageeval;

import static java.nio.charset.StandardCharsets.UTF_8;

import dev.jagt.orchestrator.eval.ShippedRoot;
import dev.jagt.orchestrator.eval.StopTriageCase;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.TimeUnit;

final class TriageEvalWorkspace {

  private TriageEvalWorkspace() {}

  static Path throwawayRoot() {
    Path build = Path.of("build").toAbsolutePath();
    try {
      Files.createDirectories(build);
      Path root = Files.createTempDirectory(build, "triage-eval-");
      Files.writeString(root.resolve("mcp_client.js"), "// triage eval placeholder proxy\n");
      ShippedRoot.copyInto(root);
      Files.copy(
          Path.of(System.getProperty("triageEval.brief", "../roles/triage/brief.md.dist")),
          root.resolve("roles/triage/brief.md"),
          StandardCopyOption.REPLACE_EXISTING);
      Files.writeString(
          root.resolve("jagt.yml"),
          """
          orchestrator:
            projects:
              proj: { path: "%s", baseBranch: main }
            master: { mode: off }
          """
              .formatted(root.resolve("placeholder")));
      return root;
    } catch (IOException e) {
      throw new UncheckedIOException("cannot lay out the triage eval root under " + build, e);
    }
  }

  static Path freshRepo(Path root, int round) throws IOException, InterruptedException {
    Path worktree = root.resolve("repos/" + round);
    Files.createDirectories(worktree);
    Process process =
        new ProcessBuilder("git", "init", "--initial-branch=main", ".")
            .directory(worktree.toFile())
            .redirectErrorStream(true)
            .start();
    if (!process.waitFor(2, TimeUnit.MINUTES) || process.exitValue() != 0) {
      throw new IllegalStateException(
          "git init failed in "
              + worktree
              + ": "
              + new String(process.getInputStream().readAllBytes(), UTF_8));
    }
    return worktree;
  }

  static TaskState stoppedTask(Path worktree, int round, StopTriageCase stopped) {
    return TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.IN_PROGRESS)
        .ticket(tb -> tb.alias("t" + round))
        .build()
        .withWork(w -> w.withStop(new TaskStop(stopped.trigger(), 0L, stopped.evidence())));
  }
}
