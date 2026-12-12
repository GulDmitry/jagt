package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** How a resumed branch catches up with the remote and the target. */
@Component
@RequiredArgsConstructor
@Slf4j
public class BranchSync {

  private final GitCommands git;
  private final BranchQueries queries;

  /**
   * Refuses outright where both sides carry commits: a branch rewritten on the host is the
   * session's to reconcile, and moving over what only this machine has would lose it.
   */
  Counts countsAgainst(Remote remote, Path projectPath, String branch) {
    if (!queries.remoteRefExists(remote, projectPath, branch)) {
      return new Counts(false, 0, 0);
    }
    String[] counted =
        git.run(
                projectPath,
                List.of(
                    "git",
                    "rev-list",
                    "--left-right",
                    "--count",
                    remote.track(branch) + "..." + branch))
            .expectSuccess("git rev-list --count " + branch)
            .stdout()
            .strip()
            .split("\\s+", 0);
    long behind = Long.parseLong(counted[0]);
    long ahead = Long.parseLong(counted[1]);
    if (behind > 0 && ahead > 0) {
      throw new PortFailure(
          "Branch '"
              + branch
              + "' and "
              + remote.track(branch)
              + " have diverged ("
              + ahead
              + " commit(s) only here, "
              + behind
              + " only on "
              + remote.name()
              + ") — it was rewritten on the"
              + " host. `hand-off` on the task gives its session both tips and `git rebase "
              + remote.track(branch)
              + "`, then resume.");
    }
    return new Counts(true, behind, ahead);
  }

  /**
   * A fetch moves no local ref, so a branch pushed to elsewhere would resume stale and its first
   * merge of the target restage every commit the request already carries. Run inside the worktree,
   * the branch being checked out there: moving the ref from the repository is refused by git.
   */
  void fastForward(Path worktreePath, Remote remote, String branch, long behind) {
    if (behind == 0) {
      return;
    }
    git.run(worktreePath, List.of("git", "merge", "--ff-only", remote.track(branch)))
        .expectSuccess("git merge --ff-only " + remote.track(branch));
    log.atInfo()
        .setMessage("resumed branch fast-forwarded")
        .addKeyValue("branch", branch)
        .addKeyValue("commits", behind)
        .log();
  }

  /**
   * The target moves on while a request waits, so a resumed branch is replayed on top of it and
   * pushed back under a lease — the only rewrite of a pushed branch jagt makes, and only of the
   * task's own. A CONFLICTING rebase is left standing in the worktree: resolving it is the
   * session's first job. A push the lease refuses undoes the rebase, so the branch never sits
   * rewritten here and whole on origin.
   */
  void rebaseOntoTarget(Remote remote, Path worktreePath, String branch, String target) {
    // The request outliving its target is an ordinary case: there is then nothing to replay onto.
    if (git.run(worktreePath, List.of("git", "rev-parse", "--verify", "--quiet", target)).exitCode()
        != 0) {
      return;
    }
    String before = headOf(worktreePath);
    var rebased = git.run(worktreePath, List.of("git", "rebase", target));
    if (rebased.exitCode() != 0) {
      rebaseStopped(worktreePath, branch, target, rebased.stderr());
      return;
    }
    if (before.equals(headOf(worktreePath)) || remote.local()) {
      return;
    }
    pushRebased(remote, worktreePath, branch, target, before);
  }

  private void rebaseStopped(Path worktreePath, String branch, String target, String stderr) {
    // A rebase that never started is not a conflict: one left standing is what the session
    // resolves.
    if (!rebaseStanding(worktreePath)) {
      throw new PortFailure(
          "Rebasing '" + branch + "' onto " + target + " failed: " + stderr.strip());
    }
    log.atWarn()
        .setMessage("resume rebase conflicted")
        .addKeyValue("branch", branch)
        .addKeyValue("target", target)
        .addKeyValue("cause", OneLine.clipped(stderr))
        .addKeyValue("effect", "left in the worktree for the session to resolve")
        .log();
  }

  private void pushRebased(
      Remote remote, Path worktreePath, String branch, String target, String before) {
    var pushed =
        git.run(
            worktreePath,
            List.of(
                "git",
                "push",
                "--force-with-lease",
                remote.name(),
                "refs/heads/" + branch + ":refs/heads/" + branch));
    if (pushed.exitCode() != 0) {
      // The push's own words are the diagnosis, so a failed undo rides along rather than replacing
      // them.
      var undone = git.run(worktreePath, List.of("git", "reset", "--hard", before));
      throw new PortFailure(
          "Branch '"
              + branch
              + "' was rebased onto "
              + target
              + " and the"
              + " push was refused: "
              + pushed.stderr().strip()
              + (undone.exitCode() == 0
                  ? " — the rebase was undone."
                  : " — undoing the rebase ALSO failed: " + undone.stderr().strip()));
    }
    log.atInfo()
        .setMessage("resumed branch rebased")
        .addKeyValue("branch", branch)
        .addKeyValue("target", target)
        .log();
  }

  /** Whether a rebase is standing in the worktree: git keeps one under a directory of its own. */
  private boolean rebaseStanding(Path worktreePath) {
    return List.of("rebase-merge", "rebase-apply").stream()
        .map(kept ->
            git.run(worktreePath, List.of("git", "rev-parse", "--git-path", kept)).stdout().strip())
        .anyMatch(path -> !path.isBlank() && Files.exists(worktreePath.resolve(path)));
  }

  private String headOf(Path worktreePath) {
    return git.run(worktreePath, List.of("git", "rev-parse", "HEAD"))
        .expectSuccess("git rev-parse HEAD in " + worktreePath)
        .stdout()
        .strip();
  }

  /**
   * A resumed branch this machine never had comes from the REQUEST's branch; its target holds none
   * of the work.
   */
  String resumeBase(Remote remote, Path projectPath, String branch, String base) {
    return queries.remoteRefExists(remote, projectPath, branch) ? remote.track(branch) : base;
  }

  /**
   * What separates a branch from the remote's copy of it: {@code tracked} is false where the remote
   * has none.
   */
  record Counts(boolean tracked, long behind, long ahead) {}
}
