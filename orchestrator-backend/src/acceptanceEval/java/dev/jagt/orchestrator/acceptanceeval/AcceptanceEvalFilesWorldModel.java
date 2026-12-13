package dev.jagt.orchestrator.acceptanceeval;

import static java.nio.charset.StandardCharsets.UTF_8;

import dev.jagt.orchestrator.config.role.RoleOptions;
import dev.jagt.orchestrator.eval.AcceptanceCase;
import dev.jagt.orchestrator.eval.AcceptanceRoleYml;
import dev.jagt.orchestrator.eval.EvalGit;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

final class AcceptanceEvalFilesWorldModel {

  private AcceptanceEvalFilesWorldModel() {}

  static Path worktreeFor(Path repo, AcceptanceCase deployed)
      throws IOException, InterruptedException {
    Files.createDirectories(repo);
    EvalGit.run(repo, "init", "--initial-branch=main", ".");
    EvalGit.run(repo, "config", "user.email", "eval@example.com");
    EvalGit.run(repo, "config", "user.name", "jagt acceptance eval");
    Files.writeString(repo.resolve("README.md"), "baseline\n");
    EvalGit.run(repo, "add", "README.md");
    EvalGit.run(repo, "commit", "-m", "Baseline");
    for (String change : deployed.landing().deploy().diff()) {
      String[] fileAndWhat = change.split(": ", 2);
      Path target = repo.resolve(fileAndWhat[0]);
      Files.createDirectories(target.getParent());
      Files.writeString(target, fileAndWhat[1] + "\n");
      EvalGit.run(repo, "add", fileAndWhat[0]);
    }
    EvalGit.run(repo, "commit", "-m", deployed.ticket().title());
    return repo;
  }

  static String head(Path repo) throws IOException, InterruptedException {
    Process process =
        new ProcessBuilder("git", "rev-parse", "--short", "HEAD").directory(repo.toFile()).start();
    String sha = new String(process.getInputStream().readAllBytes(), UTF_8).strip();
    if (!process.waitFor(2, TimeUnit.MINUTES) || process.exitValue() != 0) {
      throw new IllegalStateException("git rev-parse HEAD failed in " + repo);
    }
    return sha;
  }

  static void writeRole(String environment, String landed, RoleOptions.Flows flows)
      throws IOException {
    Path folder = AcceptanceEvalWorkspace.root().resolve("roles/acceptance");
    Files.createDirectories(folder);
    Files.writeString(folder.resolve("role.yml"), AcceptanceRoleYml.of(environment, landed, flows));
  }

  static void writeConfig(Path configFile, Path projectPath) throws IOException {
    Files.createDirectories(configFile.getParent());
    Files.writeString(
        configFile,
        """
        orchestrator:
          projects:
            proj: { path: "%s", baseBranch: main }
          master: { mode: off }
        """
            .formatted(projectPath));
  }
}
