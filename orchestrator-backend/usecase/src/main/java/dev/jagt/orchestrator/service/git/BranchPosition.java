package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** Where a worktree's branch stands against its target and the remote. */
@Slf4j
@Service
@RequiredArgsConstructor
public class BranchPosition {

  private final GitCommands git;

  /**
   * Whether this worktree's branch carries commits its target does not hold. Read in the worktree
   * against the remote-tracking ref the repository already has: a ship asks what is here, not what
   * the host has since gained.
   */
  public boolean aheadOfTarget(Path projectPath, Path worktree, String targetBranch) {
    Remote remote = git.remote(projectPath);
    return git.locked(projectPath, () -> hasCommitsAhead(remote, worktree, targetBranch));
  }

  private boolean hasCommitsAhead(Remote remote, Path worktree, String targetBranch) {
    return !"0"
        .equals(
            git.run(
                    worktree,
                    List.of("git", "rev-list", "--count", remote.track(targetBranch) + "..HEAD"))
                .expectSuccess("git rev-list count in " + worktree)
                .stdout()
                .trim());
  }

  /**
   * Whether a merge commit of the remote's target, fetched now, took this worktree's HEAD in as a
   * parent: a branch cut from the target and never committed to is inside it too, and a squash or
   * fast-forward leaves no such parent. A fetch that fails throws: the answer is unknown, not "not
   * merged".
   */
  public boolean mergedIntoTarget(Path projectPath, Path worktree, String targetBranch) {
    Remote remote = git.remote(projectPath);
    return git.locked(
        projectPath, () -> mergeTookHead(remote, projectPath, worktree, targetBranch));
  }

  private boolean mergeTookHead(
      Remote remote, Path projectPath, Path worktree, String targetBranch) {
    String target = remote.track(targetBranch);
    String fetched = projectPath + "\n" + target;
    if (!SweepFetches.made(fetched)) {
      git.fetchBranch(remote, worktree, targetBranch)
          .expectSuccess("git fetch " + target + " in " + worktree);
      SweepFetches.record(fetched);
    }
    String head =
        git.run(worktree, List.of("git", "rev-parse", "HEAD"))
            .expectSuccess("git rev-parse in " + worktree)
            .stdout()
            .strip();
    return git.run(
            worktree,
            List.of(
                "git",
                "rev-list",
                "--merges",
                "--parents",
                "--ancestry-path",
                head + ".." + target))
        .stdout()
        .lines()
        .anyMatch(line -> Stream.of(line.strip().split("\\s+")).skip(2).anyMatch(head::equals));
  }

  /**
   * Whether HEAD is not what the remote holds; a branch never pushed has no such ref and counts as
   * new.
   */
  public boolean unpublished(Path projectPath, Path worktree) {
    Remote remote = git.remote(projectPath);
    return !remote.local()
        && git.locked(
            projectPath,
            () -> {
              String head =
                  git.run(worktree, List.of("git", "rev-parse", "HEAD"))
                      .expectSuccess("git rev-parse in " + worktree)
                      .stdout()
                      .strip();
              return pushedTipIn(remote, worktree).filter(head::equals).isEmpty();
            });
  }

  /**
   * The commit the remote holds for this worktree's branch, empty for a branch never pushed: read
   * from the tracking ref, else from the remote itself, which a push by URL leaves untracked.
   */
  public Optional<String> pushedTip(Path projectPath, Path worktree) {
    Remote remote = git.remote(projectPath);
    return remote.local()
        ? Optional.empty()
        : git.locked(projectPath, () -> pushedTipIn(remote, worktree));
  }

  private Optional<String> pushedTipIn(Remote remote, Path worktree) {
    String branch =
        git.run(worktree, List.of("git", "rev-parse", "--abbrev-ref", "HEAD"))
            .expectSuccess("git rev-parse branch in " + worktree)
            .stdout()
            .strip();
    var tracked =
        git.run(
            worktree,
            List.of("git", "rev-parse", "--verify", "--quiet", remote.trackingRef(branch)));
    return tracked.exitCode() == 0
        ? Optional.of(tracked.stdout().strip())
        : listed(remote, worktree, branch);
  }

  private Optional<String> listed(Remote remote, Path worktree, String branch) {
    String ref = "refs/heads/" + branch;
    var listed = git.run(worktree, List.of("git", "ls-remote", remote.name(), ref));
    if (listed.exitCode() != 0) {
      log.atWarn()
          .setMessage("pushed tip unread")
          .addKeyValue("branch", branch)
          .addKeyValue("ref", ref)
          .addKeyValue(
              "cause", "exit " + listed.exitCode() + " " + OneLine.clipped(listed.stderr()))
          .addKeyValue("effect", "the pushed tip stays blank")
          .log();
      return Optional.empty();
    }
    return listed
        .stdout()
        .lines()
        .filter(line -> line.endsWith("\t" + ref))
        .map(line -> line.substring(0, line.indexOf('\t')))
        .findFirst();
  }
}
