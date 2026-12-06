package dev.jagt.orchestrator.service.git;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.worktree.LsofWorktreeProcesses;
import dev.jagt.orchestrator.adapter.worktree.NoWorktreeContainers;
import dev.jagt.orchestrator.config.OrchestratorPaths;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.testing.FakeHost;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class GitRepos {

  public static final Duration TIMEOUT = Duration.ofSeconds(30);

  private GitRepos() {}

  public static DeployWorktreePaths worktreePaths(Path root) {
    ConfigService config = mock(ConfigService.class);
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "repo", configured(root, "repo"),
                        "api", configured(root, "api"),
                        "web", configured(root, "web"))));
    return new DeployWorktreePaths(
        config,
        new OrchestratorPaths(
            OrchestratorProperties.defaults()
                .withRoot(root.toString())
                .withData(root.resolve("data").toString()),
            FakeHost.machine()));
  }

  private static ProjectConfig configured(Path root, String name) {
    return new ProjectConfig(root.resolve(name).toString(), "origin/main", "dev", List.of());
  }

  public static GitCommands commands(Processes runner) {
    return new GitCommands(runner, _ -> Optional.empty());
  }

  public static WorktreeRemoval removal(GitCommands commands, Processes runner) {
    return new WorktreeRemoval(
        commands, new LsofWorktreeProcesses(runner), new NoWorktreeContainers());
  }

  public static WorktreeCreation creation(GitCommands commands, Processes runner) {
    WorktreeRemoval removal = removal(commands, runner);
    BranchQueries queries = new BranchQueries(commands);
    CheckoutFreeing freeing = new CheckoutFreeing(commands, queries);
    WorktreeCuts cuts = new WorktreeCuts(commands, removal);
    BranchSync sync = new BranchSync(commands, queries);
    return new WorktreeCreation(
        commands,
        queries,
        freeing,
        cuts,
        new WorktreeResumption(commands, freeing, sync, cuts, removal));
  }

  public static WorktreeDisposal disposal(GitCommands commands, Processes runner) {
    return new WorktreeDisposal(commands, FakeHost.machine(), removal(commands, runner));
  }

  public static RepositoryReads reads(GitCommands commands, Processes runner) {
    return new RepositoryReads(commands, FakeHost.machine(), removal(commands, runner));
  }

  public static DeployState deployState(GitCommands commands, DeployWorktreePaths paths) {
    return new DeployState(commands, paths, new WorktreeConflicts(commands));
  }

  public static DeployLeftovers leftovers(
      GitCommands commands, DeployWorktreePaths paths, Processes runner) {
    return new DeployLeftovers(commands, deployState(commands, paths), removal(commands, runner));
  }

  public static GitDeploy deploy(
      GitCommands commands, DeployWorktreePaths paths, Processes runner) {
    return new GitDeploy(
        commands,
        deployState(commands, paths),
        leftovers(commands, paths, runner),
        new WorktreeConflicts(commands),
        removal(commands, runner));
  }

  public static RevertState revertState(GitCommands commands, DeployWorktreePaths paths) {
    return new RevertState(commands, paths, new WorktreeConflicts(commands));
  }

  public static GitRevert revert(
      GitCommands commands, DeployWorktreePaths paths, Processes runner) {
    return new GitRevert(
        commands,
        revertState(commands, paths),
        new WorktreeConflicts(commands),
        removal(commands, runner));
  }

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

  public static Path cloneWithDev(Processes runner, Path dir) throws IOException {
    Path repo = clone(runner, dir, "repo", "base");
    git(runner, repo, "push", "-q", "origin", "main:dev");
    return repo;
  }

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
    Path repo = clone(runner, dir, "repo", "base");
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

  public static void stage(Processes runner, Path worktree, String file, String content)
      throws IOException {
    Files.writeString(worktree.resolve(file), content);
    git(runner, worktree, "add", file);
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

  public static void freshWorktree(Processes runner, Path repo, Path worktree) {
    creation(commands(runner), runner)
        .createWorktree(repo, worktree, "ABC-1", "origin/main", BranchStrategy.FRESH);
  }

  public static void executable(Path file, String content) throws IOException {
    Files.writeString(file, content);
    Files.setPosixFilePermissions(
        file,
        Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE));
  }

  public static Process shell(Path dir, String command) throws IOException {
    return new ProcessBuilder("/bin/sh", "-c", command)
        .directory(dir.toFile())
        .redirectErrorStream(true)
        .start();
  }
}
