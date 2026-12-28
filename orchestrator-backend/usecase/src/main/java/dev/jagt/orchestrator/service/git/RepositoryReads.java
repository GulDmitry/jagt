package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.task.repo.GitRemote;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * What a repository says about itself: git state, remote address, common directory and the folder
 * it publishes.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RepositoryReads {

  private final GitCommands git;
  private final HostMachine host;
  private final WorktreeRemoval removal;

  /**
   * One digest per entry of what git obeys around {@code worktrees}; an {@link
   * IllegalStateException}, {@link java.io.UncheckedIOException} or {@link
   * java.nio.file.InvalidPathException} where one cannot be read.
   */
  public Map<String, String> gitState(List<Path> worktrees) {
    return new GitStates(git, host, GitStates.Form.DIGEST).read(worktrees);
  }

  /** The same entries as {@link #gitState}, each as the text git obeys, secrets hidden. */
  public Map<String, String> gitContents(List<Path> worktrees) {
    return new GitStates(git, host, GitStates.Form.CONTENT).read(worktrees);
  }

  /**
   * The folder's files git does not ignore, committed on {@code branch} in {@code checkout} and
   * pushed there alone; whether the branch differs from the base branch. It continues the branch's
   * remote tip only if {@code fromBranch}.
   */
  public boolean publishFolder(
      String projectKey,
      ProjectConfig project,
      Path folder,
      String branch,
      String message,
      Path checkout,
      boolean fromBranch) {
    return new WorkspaceBranch(git, removal)
        .publish(projectKey, project, folder, branch, message, checkout, fromBranch);
  }

  /**
   * The given files, by path in the repository, committed on {@code branch} in {@code checkout} and
   * pushed there alone, continuing the branch's remote tip while it holds work not yet in the base;
   * whether the branch differs from the base branch.
   */
  public boolean publishFiles(
      String projectKey,
      ProjectConfig project,
      Map<String, String> contents,
      String branch,
      String message,
      Path checkout) {
    return new WorkspaceBranch(git, removal)
        .publishFiles(projectKey, project, contents, branch, message, checkout);
  }

  /** The remote's address; blank for a repository kept on this machine. */
  public String remoteUrl(Path projectPath) {
    Remote remote = git.remote(projectPath);
    if (remote.local()) {
      return "";
    }
    return git.locked(
        projectPath,
        () ->
            GitRemote.withoutCredentials(
                git.run(projectPath, List.of("git", "remote", "get-url", remote.name()))
                    .expectSuccess("git remote get-url " + remote.name() + " in " + projectPath)
                    .stdout()
                    .trim()));
  }

  /** The commit {@code baseBranch} stands at in the repository, as its last fetch left it. */
  public String baseCommit(Path projectPath, String baseBranch) {
    Remote remote = git.remote(projectPath);
    String ref = remote.track(remote.branchOf(baseBranch));
    return git.locked(
        projectPath,
        () ->
            git.run(projectPath, List.of("git", "rev-parse", "--verify", ref + "^{commit}"))
                .expectSuccess("git rev-parse " + ref + " in " + projectPath)
                .stdout()
                .trim());
  }

  public Path gitCommonDir(Path projectPath) {
    return git.locked(
        projectPath,
        () -> {
          String dir =
              git.run(
                      projectPath,
                      List.of("git", "rev-parse", "--path-format=absolute", "--git-common-dir"))
                  .expectSuccess("git rev-parse --git-common-dir")
                  .stdout();
          return Path.of(dir.trim());
        });
  }
}
