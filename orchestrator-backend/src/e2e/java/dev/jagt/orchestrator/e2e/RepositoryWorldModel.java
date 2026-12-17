package dev.jagt.orchestrator.e2e;

import static java.nio.charset.StandardCharsets.UTF_8;

import dev.jagt.orchestrator.service.git.TaskBranches;
import dev.jagt.orchestrator.task.repo.GitRemote;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.slf4j.LoggerFactory;

final class RepositoryWorldModel {

  private RepositoryWorldModel() {}

  static void createRepositoryWithOrigin(Path origin, Path repo)
      throws IOException, InterruptedException {
    Files.createDirectories(origin);
    Files.createDirectories(repo);
    git(origin, "init", "--bare", "--initial-branch=main", ".");
    git(repo, "init", "--initial-branch=main", ".");
    git(repo, "config", "user.email", "e2e@example.com");
    git(repo, "config", "user.name", "jagt e2e");
    Files.writeString(repo.resolve("README.md"), "e2e fixture\n");
    git(repo, "add", "README.md");
    git(repo, "commit", "-m", "Initial commit");
    git(repo, "remote", "add", "origin", remoteUrl(origin));
    git(repo, "push", "-u", "origin", "main");
    git(repo, "push", "origin", "main:refs/heads/dev");
  }

  static String remoteUrl(Path origin) {
    return "file://" + origin;
  }

  static String requestUrl(Path origin) {
    return "https://code.example/"
        + GitRemote.projectPath(remoteUrl(origin))
        + "/-/merge_requests/1";
  }

  static void resetDeployBranch(Path repo) {
    gitQuietly(repo, "push", "--force", "origin", "origin/main:refs/heads/dev");
  }

  static void commitOnDeployBranch(Path repo, String file, String content)
      throws IOException, InterruptedException {
    git(repo, "fetch", "origin");
    git(repo, "checkout", "-B", "e2e-deploy-side", "origin/dev");
    Files.writeString(repo.resolve(file), content);
    git(repo, "add", file);
    git(repo, "commit", "-m", "Someone else changed " + file);
    git(repo, "push", "origin", "e2e-deploy-side:dev");
    git(repo, "checkout", "main");
  }

  static void forgetTask(Path repo, Path worktree, String branch) {
    gitQuietly(repo, "worktree", "remove", "--force", worktree.toString());
    gitQuietly(
        repo,
        "worktree",
        "remove",
        "--force",
        worktree.resolveSibling(worktree.getFileName() + "-deploy").toString());
    gitQuietly(
        repo,
        "worktree",
        "remove",
        "--force",
        worktree.resolveSibling(worktree.getFileName() + "-revert").toString());
    for (Path diffCheckout : diffCheckouts(repo)) {
      gitQuietly(repo, "worktree", "remove", "--force", diffCheckout.toString());
    }
    gitQuietly(repo, "worktree", "prune");
    gitQuietly(repo, "branch", "-D", branch);
    gitQuietly(repo, "branch", "-D", TaskBranches.deploy(branch));
    gitQuietly(repo, "branch", "-D", "jagt-revert-" + branch);
    gitQuietly(repo, "push", "origin", "--delete", branch);
  }

  private static List<Path> diffCheckouts(Path repo) {
    try {
      return git(repo, "worktree", "list", "--porcelain")
          .lines()
          .filter(line -> line.startsWith("worktree "))
          .map(line -> Path.of(line.substring("worktree ".length())))
          .filter(path -> path.getFileName().toString().startsWith("jagt-diff-"))
          .toList();
    } catch (InterruptedException _) {
      Thread.currentThread().interrupt();
      return List.of();
    } catch (IOException | IllegalStateException _) {
      return List.of();
    }
  }

  private static void gitQuietly(Path cwd, String... args) {
    try {
      git(cwd, args);
    } catch (InterruptedException _) {
      Thread.currentThread().interrupt();
    } catch (IOException | IllegalStateException failure) {
      // quiet by contract: a failed call must not mask the test's own failure
      LoggerFactory.getLogger(RepositoryWorldModel.class)
          .atDebug()
          .setMessage("git quiet")
          .addKeyValue("cause", failure)
          .log();
    }
  }

  static String git(Path cwd, String... args) throws IOException, InterruptedException {
    List<String> command = new ArrayList<>(List.of("git"));
    command.addAll(List.of(args));
    Process process =
        new ProcessBuilder(command).directory(cwd.toFile()).redirectErrorStream(true).start();
    String output = new String(process.getInputStream().readAllBytes(), UTF_8);
    if (!process.waitFor(60, TimeUnit.SECONDS) || process.exitValue() != 0) {
      throw new IllegalStateException(
          "git " + String.join(" ", args) + " failed in " + cwd + ": " + output);
    }
    return output;
  }
}
