package dev.jagt.orchestrator.service.git;

import static dev.jagt.orchestrator.service.git.GitRepos.PushedBranches.cloneWithDev;
import static dev.jagt.orchestrator.service.git.GitRepos.bareClone;
import static dev.jagt.orchestrator.service.git.GitRepos.commit;
import static dev.jagt.orchestrator.service.git.GitRepos.emptyRepo;
import static dev.jagt.orchestrator.service.git.GitRepos.git;

import dev.jagt.orchestrator.port.host.Processes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class GitScenariosModel {

  private GitScenariosModel() {}

  public static Path cloneWithTask(Processes runner, Path dir) throws IOException {
    Path repo = cloneWithDev(runner, dir);
    git(runner, repo, "checkout", "-q", "-b", "ABC-1");
    Files.writeString(repo.resolve("g.txt"), "task");
    commit(runner, repo, "task");
    return repo;
  }

  public static Path cloneWithConflictingTask(Processes runner, Path dir) throws IOException {
    Path repo = cloneWithDev(runner, dir);
    git(runner, repo, "fetch", "-q");
    git(runner, repo, "checkout", "-q", "-b", "_dev", "origin/dev");
    Files.writeString(repo.resolve("f.txt"), "dev change");
    git(runner, repo, "commit", "-qam", "dev only");
    git(runner, repo, "push", "-q", "origin", "_dev:dev");
    git(runner, repo, "checkout", "-q", "-b", "ABC-1", "main");
    Files.writeString(repo.resolve("f.txt"), "task change");
    git(runner, repo, "commit", "-qam", "task");
    git(runner, repo, "push", "-q", "origin", "ABC-1");
    return repo;
  }

  public static Path cloneWithDeployedFeatureBranch(Processes runner, Path dir) throws IOException {
    Path repo = cloneWithFeatureBranch(runner, dir);
    git(runner, repo, "checkout", "-q", "main");
    return repo;
  }

  public static Path cloneWithFeatureBranch(Processes runner, Path dir) throws IOException {
    Path repo = bareClone(runner, dir, "repo");
    Files.writeString(repo.resolve("base.txt"), "base");
    commit(runner, repo, "base");
    git(runner, repo, "push", "-q", "origin", "main");
    git(runner, repo, "push", "-q", "origin", "main:dev");
    git(runner, repo, "checkout", "-q", "-b", "ABC-1");
    Files.writeString(repo.resolve("feature.txt"), "the feature");
    commit(runner, repo, "feature");
    git(runner, repo, "push", "-q", "origin", "ABC-1");
    return repo;
  }

  public static void pushDevChange(Processes runner, Path repo, String file, String content)
      throws IOException {
    git(runner, repo, "fetch", "-q");
    git(runner, repo, "checkout", "-q", "-B", "_dev", "origin/dev");
    Files.writeString(repo.resolve(file), content);
    commit(runner, repo, "dev change");
    git(runner, repo, "push", "-q", "origin", "_dev:dev");
    git(runner, repo, "checkout", "-q", "main");
  }

  public static Path cloneWithPushedTask(Processes runner, Path dir) throws IOException {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    git(runner, repo, "checkout", "-qb", "ABC-1");
    Files.writeString(repo.resolve("task.txt"), "the task's work");
    commit(runner, repo, "work");
    git(runner, repo, "push", "-q", "origin", "ABC-1");
    git(runner, repo, "checkout", "-q", "main");
    return repo;
  }

  public static void refusePushes(Processes runner, Path repo, Path dir) {
    git(runner, repo, "remote", "set-url", "--push", "origin", dir.resolve("gone.git").toString());
  }

  public static void shipRelease(Processes runner, Path repo) throws IOException {
    Files.writeString(repo.resolve("release.txt"), "shipped while the request waited");
    commit(runner, repo, "release");
    git(runner, repo, "push", "-q", "origin", "main");
  }

  public static Path siblingClone(Processes runner, Path dir, Path origin, String name) {
    Path sibling = dir.resolve(name);
    git(runner, dir, "clone", "-q", origin.toString(), sibling.toString());
    return sibling;
  }

  public static Path localRepoWithTask(Processes runner, Path dir) throws IOException {
    Path repo = emptyRepo(runner, dir);
    Files.writeString(repo.resolve("f.txt"), "base");
    commit(runner, repo, "base");
    git(runner, repo, "branch", "dev");
    git(runner, repo, "checkout", "-q", "-b", "ABC-1");
    Files.writeString(repo.resolve("g.txt"), "task");
    commit(runner, repo, "task");
    return repo;
  }
}
