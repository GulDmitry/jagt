package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Which branch is where: checked out, present, published, ahead of its base. */
@Component
@RequiredArgsConstructor
@Slf4j
public class BranchQueries {

  private final GitCommands git;

  /** Which worktree (the base repo included) has {@code branch} checked out, if any. */
  Optional<Path> checkoutOf(Path projectPath, String branch) {
    var listed = git.run(projectPath, List.of("git", "worktree", "list", "--porcelain"));
    Path worktree = null;
    for (String line : listed.stdout().lines().map(String::strip).toList()) {
      if (line.startsWith("worktree ")) {
        worktree = Path.of(line.substring("worktree ".length()));
      } else if (line.equals("branch refs/heads/" + branch)) {
        return Optional.ofNullable(worktree);
      }
    }
    return Optional.empty();
  }

  /**
   * A worktree of {@code projectPath}, its own checkout aside, that has {@code branch} checked out.
   */
  public Optional<Path> worktreeOf(Path projectPath, String branch) {
    return git.locked(
        projectPath,
        () ->
            checkoutOf(projectPath, branch)
                .filter(
                    worktree -> !Directories.real(worktree).equals(Directories.real(projectPath))));
  }

  public boolean branchExists(Path projectPath, String branch) {
    return git.locked(
        projectPath,
        () ->
            git.run(
                        projectPath,
                        List.of("git", "rev-parse", "--verify", "--quiet", "refs/heads/" + branch))
                    .exitCode()
                == 0);
  }

  /**
   * Commits on the branch, or on its copy at the remote, that the base does not hold: work a
   * recreate would lose.
   */
  public boolean holdsOwnCommits(Path projectPath, String branch, String baseBranch) {
    Remote remote = git.remote(projectPath);
    String base = remote.track(remote.branchOf(baseBranch));
    return git.locked(projectPath, () -> commitsBeyondBase(remote, projectPath, branch, base));
  }

  private boolean commitsBeyondBase(Remote remote, Path projectPath, String branch, String base) {
    List<String> command =
        new ArrayList<>(List.of("git", "rev-list", "--count", "^" + base, "refs/heads/" + branch));
    if (remoteRefExists(remote, projectPath, branch)) {
      command.add(remote.trackingRef(branch));
    }
    return !"0"
        .equals(
            git.run(projectPath, command)
                .expectSuccess("git rev-list --count " + branch)
                .stdout()
                .strip());
  }

  /**
   * Whether HEAD holds the branch as the remote has it now: fetched first, since a branch stacked
   * on moves.
   */
  public boolean standsOn(Path worktreePath, String branch) {
    Remote remote = git.remote(worktreePath);
    return git.locked(
        worktreePath,
        () ->
            git.fetchBranch(remote, worktreePath, branch).exitCode() == 0
                && git.run(
                            worktreePath,
                            List.of(
                                "git", "merge-base", "--is-ancestor", remote.track(branch), "HEAD"))
                        .exitCode()
                    == 0);
  }

  /**
   * Asked over the network, not of {@code refs/remotes}: a just-pushed branch is absent until the
   * next fetch.
   */
  public boolean remoteBranchExists(Path projectPath, String branch) {
    Remote remote = git.remote(projectPath);
    return git.locked(projectPath, () -> listedAtRemote(remote, projectPath, branch));
  }

  private boolean listedAtRemote(Remote remote, Path projectPath, String branch) {
    return remote.local()
        ? branchExists(projectPath, branch)
        : git.run(
                    projectPath,
                    List.of("git", "ls-remote", "--exit-code", "--heads", remote.name(), branch))
                .exitCode()
            == 0;
  }

  /**
   * The just-fetched remote-tracking ref, asked of refs rather than over the network; a local
   * repository has none.
   */
  boolean remoteRefExists(Remote remote, Path projectPath, String branch) {
    return !remote.local()
        && git.run(
                    projectPath,
                    List.of("git", "rev-parse", "--verify", "--quiet", remote.trackingRef(branch)))
                .exitCode()
            == 0;
  }

  boolean branchPresent(Path projectPath, String branch) {
    return git.run(
                projectPath,
                List.of("git", "rev-parse", "--verify", "--quiet", "refs/heads/" + branch))
            .exitCode()
        == 0;
  }
}
