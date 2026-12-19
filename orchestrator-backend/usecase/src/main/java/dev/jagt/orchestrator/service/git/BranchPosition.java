package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Where a worktree's branch stands against its target and the remote. */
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
   * A remote branch, other than the target and {@code ownBranch}, whose commits the target lacks
   * and this worktree's HEAD holds, as themselves or as patch-id copies: work stacked on a base
   * nobody recorded. Read against the remote-tracking refs the repository already has.
   */
  public Optional<String> unrecordedBase(
      Path projectPath, Path worktree, String targetBranch, String ownBranch) {
    Remote remote = git.remote(projectPath);
    return remote.local()
        ? Optional.empty()
        : git.locked(
            projectPath,
            () ->
                unmergedBranches(remote, worktree, targetBranch).stream()
                    .filter(branch -> !branch.equals(targetBranch) && !branch.equals(ownBranch))
                    .filter(branch -> headHolds(remote, worktree, targetBranch, branch))
                    .findFirst());
  }

  private List<String> unmergedBranches(Remote remote, Path worktree, String targetBranch) {
    String prefix = "refs/remotes/" + remote.name() + "/";
    return git.run(
            worktree,
            List.of(
                "git",
                "for-each-ref",
                "--no-merged=" + remote.track(targetBranch),
                "--format=%(refname)",
                prefix))
        .expectSuccess("git for-each-ref in " + worktree)
        .stdout()
        .lines()
        .map(String::strip)
        .map(ref -> ref.substring(prefix.length()))
        .filter(branch -> !branch.equals("HEAD"))
        .toList();
  }

  private boolean headHolds(Remote remote, Path worktree, String targetBranch, String branch) {
    String target = remote.track(targetBranch);
    String other = remote.track(branch);
    return sharesCommitsTheTargetLacks(worktree, target, other)
        || !git.run(
                worktree,
                List.of(
                    "git",
                    "rev-list",
                    "--left-right",
                    "--cherry-mark",
                    "--no-merges",
                    "HEAD..." + other,
                    "^" + target))
            .expectSuccess("git rev-list cherry in " + worktree)
            .stdout()
            .lines()
            .filter(line -> line.startsWith("="))
            .toList()
            .isEmpty();
  }

  private boolean sharesCommitsTheTargetLacks(Path worktree, String target, String other) {
    var base = git.run(worktree, List.of("git", "merge-base", "HEAD", other));
    return base.exitCode() == 0
        && git.run(
                    worktree,
                    List.of("git", "merge-base", "--is-ancestor", base.stdout().strip(), target))
                .exitCode()
            == 1;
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

  /** The commit the remote holds for this worktree's branch, empty for a branch never pushed. */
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
    var pushed =
        git.run(
            worktree,
            List.of("git", "rev-parse", "--verify", "--quiet", remote.trackingRef(branch)));
    return pushed.exitCode() == 0 ? Optional.of(pushed.stdout().strip()) : Optional.empty();
  }
}
