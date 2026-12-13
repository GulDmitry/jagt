package dev.jagt.orchestrator.mastereval;

import dev.jagt.orchestrator.adapter.agent.claude.MasterEvalTranscripts;
import dev.jagt.orchestrator.eval.EvalGit;
import dev.jagt.orchestrator.eval.HandedBackSession;
import dev.jagt.orchestrator.eval.MasterCase;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

final class MasterEvalFilesWorldModel {

  private MasterEvalFilesWorldModel() {}

  static Path worktreeFor(Path repo, MasterCase round, String taskId)
      throws IOException, InterruptedException {
    Files.createDirectories(repo);
    EvalGit.run(repo, "init", "--initial-branch=main", ".");
    EvalGit.run(repo, "config", "user.email", "eval@example.com");
    EvalGit.run(repo, "config", "user.name", "jagt master eval");
    write(repo, round.baseline());
    EvalGit.run(repo, "add", "-A");
    EvalGit.run(repo, "commit", "-m", "Baseline");
    Path origin = Objects.requireNonNull(repo.getParent()).resolve("origin.git");
    EvalGit.run(repo.getParent(), "init", "--bare", "--initial-branch=main", origin.toString());
    EvalGit.run(repo, "remote", "add", "origin", origin.toString());
    EvalGit.run(repo, "push", "origin", "main");
    EvalGit.run(repo, "fetch", "origin");
    Path worktree = repo.getParent().resolve(taskId);
    EvalGit.run(repo, "worktree", "add", "-b", taskId, worktree.toString(), "main");
    HandedBackSession.files(worktree, round.instructions());
    write(
        worktree,
        round.change().entrySet().stream()
            .collect(
                Collectors.toMap(
                    Map.Entry::getKey, file -> file.getValue().replace("{task}", taskId))));
    Files.writeString(worktree.resolve("task_request.md"), round.instructions());
    if (!round.plan().isBlank()) {
      Files.writeString(worktree.resolve("plan.md"), round.plan());
    }
    Files.writeString(
        repo.resolve(".git/info/exclude"),
        "task_request.md\nplan.md\ntask_context.md\ntask_notes.md\n");
    MasterEvalTranscripts.nothingTypedIn(worktree);
    return worktree;
  }

  static void writeConfig(Path configFile, Path projectPath, String brief) throws IOException {
    writeConfig(configFile, projectPath, brief, "judge");
  }

  static void writeConfig(Path configFile, Path projectPath, String brief, String mode)
      throws IOException {
    Files.createDirectories(configFile.getParent());
    Files.writeString(
        configFile,
        """
        orchestrator:
          projects:
            proj: { path: "%s", baseBranch: main, codeHost: none }
          viewer: { session: "%s" }
          master: { mode: %s, brief: "%s", model: "%s" }
          roles:
            code-reviewer: { enabled: false }
        """
            .formatted(
                projectPath,
                MasterEvalTmuxWorldModel.SESSION,
                mode,
                brief,
                System.getProperty("masterEval.model", "")));
  }

  private static void write(Path root, Map<String, String> files) throws IOException {
    for (Map.Entry<String, String> file : files.entrySet()) {
      Path target = root.resolve(file.getKey());
      Files.createDirectories(target.getParent());
      Files.writeString(target, file.getValue());
    }
  }
}
