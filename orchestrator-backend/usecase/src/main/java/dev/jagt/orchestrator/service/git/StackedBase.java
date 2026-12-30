package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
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
   * nobody recorded. Commits up to {@code ownTips} are the task's own, on whichever branch jagt's
   * deploy put them. Read against the remote-tracking refs the repository already has.
   */
  public Optional<String> unrecordedBase(
      Path projectPath, Path worktree, String targetBranch, String ownBranch, OwnTips ownTips) {
    Remote remote = git.remote(projectPath);
    return remote.local()
        ? Optional.empty()
        : git.locked(
            projectPath,
            () ->
                unmergedBranches(remote, worktree, targetBranch).stream()
                    .filter(branch -> !branch.equals(targetBranch) && !branch.equals(ownBranch))
                    .filter(branch -> headHolds(remote, worktree, targetBranch, branch, ownTips))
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

  /** The second parent of each given merge of jagt's deploy; a one-parent merge has none. */
  public OwnTips ownTips(Path projectPath, List<String> merges) {
    return new OwnTips(
        merges.stream()
            .map(merge -> List.of("git", "rev-parse", "--verify", merge + "^2"))
            .map(command -> git.run(projectPath, command))
            .filter(result -> result.exitCode() == 0)
            .map(result -> result.stdout().strip())
            .toList());
  }

  private boolean headHolds(
      Remote remote, Path worktree, String targetBranch, String branch, OwnTips ownTips) {
    String target = remote.track(targetBranch);
    String other = remote.track(branch);
    List<String> cherry =
        new ArrayList<>(
            List.of(
                "git",
                "rev-list",
                "--left-right",
                "--cherry-mark",
                "--no-merges",
                "HEAD..." + other,
                "^" + target));
    cherry.addAll(ownTips.exclusions());
    return sharesCommitsTheTargetLacks(worktree, target, other, ownTips)
        || !git.run(worktree, cherry)
            .expectSuccess("git rev-list cherry in " + worktree)
            .stdout()
            .lines()
            .filter(line -> line.startsWith("="))
            .toList()
            .isEmpty();
  }

  private boolean sharesCommitsTheTargetLacks(
      Path worktree, String target, String other, OwnTips ownTips) {
    Set<String> headOnly = commitsLacking(worktree, "HEAD", target, ownTips);
    return commitsLacking(worktree, other, target, ownTips).stream().anyMatch(headOnly::contains);
  }

  private Set<String> commitsLacking(Path worktree, String tip, String target, OwnTips ownTips) {
    List<String> listing = new ArrayList<>(List.of("git", "rev-list", tip, "^" + target));
    listing.addAll(ownTips.exclusions());
    return git.run(worktree, listing)
        .expectSuccess("git rev-list in " + worktree)
        .stdout()
        .lines()
        .map(String::strip)
        .collect(Collectors.toSet());
  }
}
