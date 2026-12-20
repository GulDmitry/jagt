package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Whether a worktree's work stands on a remote branch nobody recorded as its base. */
@Service
@RequiredArgsConstructor
public class StackedBase {

  private final GitCommands git;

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
        .filter(branch -> !"HEAD".equals(branch))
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
}
