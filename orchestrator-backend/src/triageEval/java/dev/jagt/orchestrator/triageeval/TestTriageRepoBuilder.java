package dev.jagt.orchestrator.triageeval;

import dev.jagt.orchestrator.eval.EvalGit;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public record TestTriageRepoBuilder() {

  public static TestTriageRepoBuilder triageRepo() {
    return new TestTriageRepoBuilder();
  }

  public Path build(Path root, int round) throws IOException, InterruptedException {
    Path worktree = root.resolve("repos/" + round);
    Files.createDirectories(worktree);
    EvalGit.run(worktree, "init", "--initial-branch=main", ".");
    return worktree;
  }
}
