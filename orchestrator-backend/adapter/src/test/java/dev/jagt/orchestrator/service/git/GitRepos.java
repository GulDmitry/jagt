package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.port.host.Processes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public final class GitRepos {

  public static final Duration TIMEOUT = Duration.ofSeconds(30);

  private GitRepos() {}

  public static Processes.Result git(Processes runner, Path dir, String... args) {
    List<String> command =
        new ArrayList<>(List.of("git", "-c", "user.email=t@t", "-c", "user.name=t"));
    command.addAll(List.of(args));
    return runner.run(dir, TIMEOUT, command);
  }

  public static Path originOf(Path dir, String name) {
    return dir.resolve(name + "-origin.git");
  }

  public static Path bareClone(Processes runner, Path dir, String name) {
    Path origin = originOf(dir, name);
    Path repo = dir.resolve(name);
    git(runner, dir, "init", "-q", "--bare", "-b", "main", origin.toString());
    git(runner, dir, "clone", "-q", origin.toString(), repo.toString());
    return repo;
  }

  public static Path clone(Processes runner, Path dir, String name, String content)
      throws IOException {
    Path repo = bareClone(runner, dir, name);
    Files.writeString(repo.resolve("f.txt"), content);
    commit(runner, repo, "init");
    git(runner, repo, "push", "-q", "origin", "main");
    return repo;
  }

  public static void stage(Processes runner, Path worktree, String file, String content)
      throws IOException {
    Files.writeString(worktree.resolve(file), content);
    git(runner, worktree, "add", file);
  }

  public static Path emptyRepo(Processes runner, Path dir) {
    return emptyRepo(runner, dir, "repo");
  }

  public static Path emptyRepo(Processes runner, Path dir, String name) {
    Path repo = dir.resolve(name);
    git(runner, dir, "init", "-q", "-b", "main", repo.toString());
    git(runner, repo, "commit", "-q", "--allow-empty", "-m", "init");
    return repo;
  }

  public static void commit(Processes runner, Path repo, String message) {
    git(runner, repo, "add", ".");
    git(runner, repo, "commit", "-qm", message);
  }

  public static void addWorktree(Processes runner, Path repo, Path worktree, String branch) {
    git(runner, repo, "worktree", "add", "-q", "-b", branch, worktree.toString());
  }

  public static final class PushedBranches {

    private PushedBranches() {}

    public static Path cloneWithDev(Processes runner, Path dir) throws IOException {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      git(runner, repo, "push", "-q", "origin", "main:dev");
      return repo;
    }

    public static void pushBranchWithCommit(
        Processes runner, Path repo, String branch, String file, String content)
        throws IOException {
      git(runner, repo, "checkout", "-q", "-b", branch);
      Files.writeString(repo.resolve(file), content);
      commit(runner, repo, content);
      git(runner, repo, "push", "-q", "origin", branch);
    }
  }
}
