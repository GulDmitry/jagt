package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.worktree.WorktreeContainers;
import dev.jagt.orchestrator.port.worktree.WorktreeProcesses;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.testing.FakeHost;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorktreeLifecycleTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner();
  private final GitCommands commands = GitRepos.commands(runner);
  private final WorktreeCreation creation = GitRepos.creation(commands, runner);
  private final BranchQueries queries = new BranchQueries(commands);
  private final CheckoutFreeing freeing = new CheckoutFreeing(commands, queries);
  private final WorktreeDisposal disposal = GitRepos.disposal(commands, runner);
  private final RepositoryReads reads = GitRepos.reads(commands, runner);

  @Nested
  class CutFromOrigin {
    @Test
    void cutsTheWorktreeFromFreshlyFetchedUpstreamEvenWhenBaseBranchIsSpelledLocally()
        throws Exception {
      final Path repo = GitRepos.clone(runner, dir, "repo", "base");
      Path other = GitRepos.siblingClone(runner, dir, GitRepos.originOf(dir, "repo"), "other");
      Files.writeString(other.resolve("f.txt"), "moved on");
      GitRepos.git(runner, other, "commit", "-qam", "ahead");
      GitRepos.git(runner, other, "push", "-q", "origin", "main");

      creation.createWorktree(repo, dir.resolve("wt"), "ABC-1", "main", BranchStrategy.FRESH);

      assertThat(dir.resolve("wt").resolve("f.txt")).hasContent("moved on");
    }

    @Test
    void startsBranchFreshFromBaseWhenReopenedTicketRecreatesIt() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
      Files.writeString(repo.resolve("f.txt"), "stale merged work");
      GitRepos.git(runner, repo, "commit", "-qam", "old");
      GitRepos.git(runner, repo, "checkout", "-q", "main");

      creation.createWorktree(
          repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RECREATE);

      assertThat(dir.resolve("wt").resolve("f.txt")).hasContent("base");
    }

    @Test
    void leavesTheTaskBranchWithoutTheBaseBranchAsUpstream() throws Exception {
      Path origin = dir.resolve("origin.git");
      Path repo = dir.resolve("repo");
      GitRepos.git(runner, dir, "init", "-q", "--bare", "-b", "release", origin.toString());
      GitRepos.git(runner, dir, "clone", "-q", origin.toString(), repo.toString());
      Files.writeString(repo.resolve("f.txt"), "base");
      GitRepos.commit(runner, repo, "init");
      GitRepos.git(runner, repo, "push", "-q", "origin", "release");

      creation.createWorktree(
          repo, dir.resolve("wt"), "ABC-1", "origin/release", BranchStrategy.FRESH);

      var upstream =
          GitRepos.git(runner, dir.resolve("wt"), "rev-parse", "--abbrev-ref", "ABC-1@{upstream}");
      assertThat(upstream.exitCode()).isNotZero();
    }

    @Test
    void clearsStaleLeftoverDirectoryBeforeCreatingTheWorktree() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      Path wt = dir.resolve("wt");
      Files.createDirectories(wt);
      Files.writeString(wt.resolve("leftover.txt"), "stale");

      creation.createWorktree(repo, wt, "ABC-1", "origin/main", BranchStrategy.FRESH);

      assertThat(wt.resolve("f.txt")).hasContent("base");
    }

    @Test
    void readsTheRemoteWithoutTheTokenItsUrlCarries() throws Exception {
      GitRepos.git(runner, dir, "init", "-q", dir.toString());
      GitRepos.git(
          runner, dir, "remote", "add", "origin", "https://bot:s3cret@code.example/g/p.git");

      String remote = reads.remoteUrl(dir);

      assertThat(remote).isEqualTo("https://code.example/g/p.git");
    }

    @Test
    void cutsTaskWorktreeFromTheLocalBaseBranchWhereTheRepositoryHasNoRemote() throws Exception {
      Path repo = dir.resolve("repo");
      GitRepos.git(runner, dir, "init", "-q", "-b", "main", repo.toString());
      Files.writeString(repo.resolve("f.txt"), "base");
      GitRepos.commit(runner, repo, "init");
      WorktreeCreation creation =
          GitRepos.creation(
              new GitCommands(
                  runner, _ -> Optional.of(dev.jagt.orchestrator.task.repo.Remote.LOCAL)),
              runner);

      creation.createWorktree(repo, dir.resolve("wt"), "ABC-1", "main", BranchStrategy.FRESH);

      assertThat(dir.resolve("wt").resolve("f.txt")).hasContent("base");
    }

    @Test
    void cutsTaskWorktreeFromTheRemoteTheProjectNamesInsteadOfOrigin() throws Exception {
      Path upstream = dir.resolve("upstream.git");
      Path repo = dir.resolve("repo");
      GitRepos.git(runner, dir, "init", "-q", "--bare", "-b", "main", upstream.toString());
      GitRepos.git(
          runner, dir, "clone", "-q", "-o", "upstream", upstream.toString(), repo.toString());
      Files.writeString(repo.resolve("f.txt"), "base");
      GitRepos.commit(runner, repo, "init");
      GitRepos.git(runner, repo, "push", "-q", "upstream", "main");
      WorktreeCreation creation =
          GitRepos.creation(
              new GitCommands(
                  runner, _ -> Optional.of(new dev.jagt.orchestrator.task.repo.Remote("upstream"))),
              runner);

      creation.createWorktree(
          repo, dir.resolve("wt"), "ABC-1", "upstream/main", BranchStrategy.FRESH);

      assertThat(dir.resolve("wt").resolve("f.txt")).hasContent("base");
    }
  }

  @Nested
  class ResumeFromOrigin {
    @Test
    void resumesTheBranchAsOriginHoldsItWhenItMovedOnElsewhere() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
      Files.writeString(repo.resolve("f.txt"), "task work");
      GitRepos.git(runner, repo, "commit", "-qam", "work");
      Files.writeString(repo.resolve("f.txt"), "rebased onto the new release");
      GitRepos.git(runner, repo, "commit", "-qam", "rebased");
      GitRepos.git(runner, repo, "push", "-q", "origin", "ABC-1");
      GitRepos.git(runner, repo, "reset", "--hard", "-q", "HEAD~1");
      GitRepos.git(runner, repo, "checkout", "-q", "main");

      creation.createWorktree(
          repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME);

      assertThat(dir.resolve("wt").resolve("f.txt")).hasContent("rebased onto the new release");
    }

    @Test
    void refusesToResumeBranchRewrittenOnOrigin() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
      Files.writeString(repo.resolve("f.txt"), "rebased onto the new release");
      GitRepos.git(runner, repo, "commit", "-qam", "rebased");
      GitRepos.git(runner, repo, "push", "-q", "origin", "ABC-1");
      GitRepos.git(runner, repo, "reset", "--hard", "-q", "HEAD~1");
      Files.writeString(repo.resolve("f.txt"), "the commit only this machine has");
      GitRepos.git(runner, repo, "commit", "-qam", "local");
      GitRepos.git(runner, repo, "checkout", "-q", "main");

      assertThatThrownBy(() ->
              creation.createWorktree(
                  repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("diverged");
      assertThat(dir.resolve("wt")).doesNotExist();
    }

    @Test
    void resumesPushedBranchWhoseTargetIsGoneFromOrigin() throws Exception {
      Path repo = GitRepos.cloneWithPushedTask(runner, dir);

      creation.createWorktree(
          repo,
          dir.resolve("wt"),
          "ABC-1",
          "origin/release-that-was-deleted",
          BranchStrategy.RESUME);

      assertThat(dir.resolve("wt").resolve("task.txt")).exists();
    }

    @Test
    void resumesFromTheRequestsOwnBranchWhenThisMachineNeverHadIt() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
      Files.writeString(repo.resolve("f.txt"), "the work the request shows");
      GitRepos.git(runner, repo, "commit", "-qam", "work");
      GitRepos.git(runner, repo, "push", "-q", "origin", "ABC-1");
      GitRepos.git(runner, repo, "checkout", "-q", "main");
      GitRepos.git(runner, repo, "branch", "-qD", "ABC-1");

      creation.createWorktree(
          repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME);

      assertThat(dir.resolve("wt").resolve("f.txt")).hasContent("the work the request shows");
    }

    @Test
    void resumesTheBranchWhenTheRequestTargetsBaseThatNoLongerExists() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");

      creation.createWorktree(
          repo, dir.resolve("wt"), "ABC-1", "origin/deleted-base", BranchStrategy.RESUME);

      assertThat(dir.resolve("wt")).isDirectory();
      assertThat(
              runner
                  .run(
                      dir.resolve("wt"),
                      Duration.ofSeconds(30),
                      List.of("git", "branch", "--show-current"))
                  .stdout()
                  .strip())
          .isEqualTo("ABC-1");
    }

    @Test
    void resumesBranchHoldingCommitsOriginHasNeverSeen() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
      GitRepos.git(runner, repo, "push", "-q", "origin", "ABC-1");
      Files.writeString(repo.resolve("local.txt"), "only on this machine");
      GitRepos.commit(runner, repo, "local");
      GitRepos.git(runner, repo, "checkout", "-q", "main");

      creation.createWorktree(
          repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME);

      assertThat(dir.resolve("wt").resolve("local.txt")).hasContent("only on this machine");
    }

    @Test
    void readsBranchAtOriginAsPresentOnlyOnceItWasPushed() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "branch", "ABC-1");

      assertThat(queries.remoteBranchExists(repo, "ABC-1")).isFalse();

      GitRepos.git(runner, repo, "push", "-q", "origin", "ABC-1");

      assertThat(queries.remoteBranchExists(repo, "ABC-1")).isTrue();
    }
  }

  @Nested
  class ResumeCommits {
    @Test
    void readsLeftoverBranchAsHoldingWorkOnlyOnceItCarriesCommitTheBaseLacks() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "branch", "ABC-1");

      assertThat(queries.holdsOwnCommits(repo, "ABC-1", "origin/main")).isFalse();

      GitRepos.git(runner, repo, "checkout", "-q", "ABC-1");
      Files.writeString(repo.resolve("f.txt"), "changed");
      GitRepos.git(runner, repo, "commit", "-qam", "ABC-1 Widen the column");

      assertThat(queries.holdsOwnCommits(repo, "ABC-1", "origin/main")).isTrue();
    }

    @Test
    void readsLeftoverBranchAsHoldingWorkWhenOnlyItsCopyAtOriginCarriesCommit() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
      Files.writeString(repo.resolve("f.txt"), "changed");
      GitRepos.git(runner, repo, "commit", "-qam", "ABC-1 Widen the column");
      GitRepos.git(runner, repo, "push", "-q", "origin", "ABC-1");
      GitRepos.git(runner, repo, "checkout", "-q", "main");
      GitRepos.git(runner, repo, "branch", "-qf", "ABC-1", "main");
      GitRepos.git(runner, repo, "fetch", "-q", "origin");

      assertThat(queries.holdsOwnCommits(repo, "ABC-1", "origin/main")).isTrue();
    }

    @Test
    void keepsExistingCommitsWhenReopenedTicketResumesItsBranch() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
      Files.writeString(repo.resolve("f.txt"), "task work");
      GitRepos.git(runner, repo, "commit", "-qam", "work");
      GitRepos.git(runner, repo, "checkout", "-q", "main");

      creation.createWorktree(
          repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME);

      assertThat(dir.resolve("wt").resolve("f.txt")).hasContent("task work");
    }

    @Test
    void replaysResumedBranchOnTheTargetItMergesIntoAndPushesItBack() throws Exception {
      Path repo = GitRepos.cloneWithPushedTask(runner, dir);
      GitRepos.shipRelease(runner, repo);

      creation.createWorktree(
          repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME);

      assertThat(dir.resolve("wt").resolve("release.txt")).exists();
      assertThat(
              GitRepos.git(runner, dir.resolve("wt"), "rev-list", "--count", "origin/ABC-1..ABC-1")
                  .stdout()
                  .strip())
          .isEqualTo("0");
    }

    @Test
    void leavesConflictingResumeRebaseStandingForTheSessionToResolve() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
      Files.writeString(repo.resolve("f.txt"), "what the task made of it");
      GitRepos.git(runner, repo, "commit", "-qam", "work");
      GitRepos.git(runner, repo, "push", "-q", "origin", "ABC-1");
      GitRepos.git(runner, repo, "checkout", "-q", "main");
      Files.writeString(repo.resolve("f.txt"), "what the release made of it");
      GitRepos.git(runner, repo, "commit", "-qam", "release");
      GitRepos.git(runner, repo, "push", "-q", "origin", "main");

      creation.createWorktree(
          repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME);

      assertThat(GitRepos.git(runner, dir.resolve("wt"), "status", "--porcelain").stdout())
          .contains("UU f.txt");
      assertThat(
              GitRepos.git(
                      runner,
                      dir,
                      "--git-dir",
                      GitRepos.originOf(dir, "repo").toString(),
                      "log",
                      "-1",
                      "--format=%s",
                      "ABC-1")
                  .stdout()
                  .strip())
          .isEqualTo("work");
    }

    @Test
    void leavesTheResumedBranchWithoutAnUpstreamEvenWhenItWasPushedWithOne() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
      GitRepos.git(runner, repo, "push", "-q", "-u", "origin", "ABC-1");
      GitRepos.git(runner, repo, "checkout", "-q", "main");

      creation.createWorktree(
          repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME);

      assertThat(
              GitRepos.git(
                      runner, dir.resolve("wt"), "rev-parse", "--abbrev-ref", "ABC-1@{upstream}")
                  .exitCode())
          .isNotZero();
    }

    @Test
    void refusesResumeWhoseRebaseOntoTheTargetCannotStart() throws Exception {
      Path repo = GitRepos.cloneWithPushedTask(runner, dir);
      GitRepos.shipRelease(runner, repo);
      Path hook = repo.resolve(".git/hooks/pre-rebase");
      Files.writeString(hook, "#!/bin/sh\nexit 1\n");
      Files.setPosixFilePermissions(hook, PosixFilePermissions.fromString("rwxr-xr-x"));

      assertThatThrownBy(() ->
              creation.createWorktree(
                  repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("Rebasing 'ABC-1' onto origin/main failed");
    }
  }

  @Nested
  class BranchOwnership {
    @Test
    void findsTheWorktreeSomeoneElseCutOnTheTaskBranch() throws Exception {
      Path repo = GitRepos.emptyRepo(runner, dir);
      GitRepos.addWorktree(runner, repo, dir.resolve("by-hand"), "ABC-1");

      Optional<Path> found = queries.worktreeOf(repo, "ABC-1");

      assertThat(found).contains(dir.resolve("by-hand").toRealPath());
    }

    @Test
    void findsNoWorktreeWhereOnlyTheRepositoryItselfHasTheBranchCheckedOut() throws Exception {
      Path repo = dir.resolve("repo");
      GitRepos.git(runner, dir, "init", "-q", "-b", "ABC-1", repo.toString());
      GitRepos.git(runner, repo, "commit", "-q", "--allow-empty", "-m", "init");

      Optional<Path> found = queries.worktreeOf(repo.toRealPath(), "ABC-1");

      assertThat(found).isEmpty();
    }

    @Test
    void refusesWhenAnotherWorktreeHoldsTheBranch() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
      runner.run(repo, Duration.ofSeconds(30), List.of("git", "checkout", "-q", "main"));
      runner.run(
          repo,
          Duration.ofSeconds(30),
          List.of("git", "worktree", "add", "-q", dir.resolve("elsewhere").toString(), "ABC-1"));

      assertThatThrownBy(() ->
              creation.createWorktree(
                  repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("elsewhere")
          .hasMessageContaining("free it there");
      assertThat(dir.resolve("wt")).doesNotExist();
    }

    @Test
    void reportsWhyTheBranchCouldNotBePutBackWhenAnotherWorktreeNowHoldsIt() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
      GitRepos.git(runner, repo, "switch", "-q", "--detach");
      GitRepos.git(
          runner, repo, "worktree", "add", "-q", dir.resolve("elsewhere").toString(), "ABC-1");

      String stopped = freeing.reattach(repo, "ABC-1");

      assertThat(stopped).contains("ABC-1").contains("elsewhere");
    }

    @Test
    void recreatesTheBranchWhenTheWorktreeHoldingItWasDeletedByHand() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "branch", "ABC-1");
      GitRepos.git(runner, repo, "worktree", "add", "-q", dir.resolve("gone").toString(), "ABC-1");
      runner.run(dir, GitRepos.TIMEOUT, List.of("rm", "-rf", dir.resolve("gone").toString()));

      creation.createWorktree(
          repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RECREATE);

      assertThat(dir.resolve("wt").resolve("f.txt")).hasContent("base");
      assertThat(GitRepos.git(runner, repo, "worktree", "list").stdout()).doesNotContain("gone");
    }

    @Test
    void readsWorktreeAsStandingOnBranchOnlyOnceItsHeadHoldsWhatOriginHasThere() throws Exception {
      final Path repo = GitRepos.clone(runner, dir, "repo", "base");
      final Path other =
          GitRepos.siblingClone(runner, dir, GitRepos.originOf(dir, "repo"), "other");
      GitRepos.git(runner, other, "checkout", "-qb", "ABC-41");
      Files.writeString(other.resolve("g.txt"), "stacked on");
      GitRepos.commit(runner, other, "ABC-41");
      GitRepos.git(runner, other, "push", "-q", "origin", "ABC-41");

      assertThat(queries.standsOn(repo, "ABC-41")).isFalse();

      GitRepos.git(runner, repo, "reset", "-q", "--hard", "origin/ABC-41");

      assertThat(queries.standsOn(repo, "ABC-41")).isTrue();
    }

    @Test
    void stillFindsTheWorktreeSomeoneElseCutOnTheTaskBranchAfterDeletingItsDirectoryByHand()
        throws Exception {
      Path repo = GitRepos.emptyRepo(runner, dir);
      GitRepos.addWorktree(runner, repo, dir.resolve("by-hand"), "ABC-1");
      Path where = dir.toRealPath().resolve("by-hand");
      Files.delete(where.resolve(".git"));
      Files.delete(where);

      Optional<Path> found = queries.worktreeOf(repo, "ABC-1");

      assertThat(found).contains(where);
    }
  }

  @Nested
  class CheckoutFreeingScenarios {
    @Test
    void freesTheBaseRepositoryWhenItStillHoldsTheBranchThisTaskNeeds() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");

      creation.createWorktree(
          repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME);

      assertThat(
              runner.run(repo, Duration.ofSeconds(30), List.of("git", "worktree", "list")).stdout())
          .contains("(detached HEAD)")
          .containsPattern("wt +\\w+ \\[ABC-1]");
    }

    @Test
    void refusesWhenTheCheckoutHoldingTheBranchHasUncommittedWork() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
      Files.writeString(repo.resolve("f.txt"), "work nobody committed");

      assertThatThrownBy(() ->
              creation.createWorktree(
                  repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("uncommitted changes");
      assertThat(dir.resolve("wt")).doesNotExist();
      assertThat(
              runner
                  .run(repo, Duration.ofSeconds(30), List.of("git", "branch", "--show-current"))
                  .stdout()
                  .strip())
          .isEqualTo("ABC-1");
    }

    @Test
    void freesTheBaseRepositoryBeforeDeletingTheBranchItStillHolds() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");

      creation.createWorktree(
          repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RECREATE);

      assertThat(dir.resolve("wt")).isDirectory();
      assertThat(
              runner
                  .run(
                      repo,
                      Duration.ofSeconds(30),
                      List.of("git", "log", "-1", "--format=%s", "ABC-1"))
                  .stdout())
          .contains("init");
    }

    @Test
    void freesCheckoutThatOnlyHasUntrackedFilesInIt() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
      Files.writeString(repo.resolve("scratch.txt"), "never added to git");

      creation.createWorktree(
          repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME);

      assertThat(dir.resolve("wt")).isDirectory();
      assertThat(repo.resolve("scratch.txt")).exists();
    }

    @Test
    void leavesTheFilesOfTheFreedCheckoutExactlyAsTheyWere() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
      Files.writeString(repo.resolve("f.txt"), "the branch's own content");
      runner.run(repo, Duration.ofSeconds(30), List.of("git", "add", "."));
      runner.run(
          repo,
          Duration.ofSeconds(30),
          List.of(
              "git",
              "-c",
              "user.email=t@t",
              "-c",
              "user.name=t",
              "commit",
              "-qm",
              "on the branch only"));

      creation.createWorktree(
          repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME);

      assertThat(repo.resolve("f.txt")).content().isEqualTo("the branch's own content");
    }
  }

  @Nested
  class CheckoutRestore {
    @Test
    void leavesTheCheckoutAloneWhenItRefusesAnExistingBranch() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");

      assertThatThrownBy(() ->
              creation.createWorktree(
                  repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.FRESH))
          .isInstanceOf(IllegalArgumentException.class);
      assertThat(
              runner
                  .run(repo, Duration.ofSeconds(30), List.of("git", "branch", "--show-current"))
                  .stdout()
                  .strip())
          .isEqualTo("ABC-1");
    }

    @Test
    void putsTheCheckoutBackWhenTheWorktreeItWasFreedForCannotBeCut() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");

      Path blockingFile = Files.writeString(dir.resolve("in-the-way"), "");

      assertThatThrownBy(() ->
              creation.createWorktree(
                  repo, blockingFile.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME))
          .isInstanceOf(RuntimeException.class);

      assertThat(
              runner
                  .run(repo, Duration.ofSeconds(30), List.of("git", "branch", "--show-current"))
                  .stdout()
                  .strip())
          .isEqualTo("ABC-1");
    }

    @Test
    void leavesRepositoryOnItsOwnBranchAloneWhenAskedToReattach() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
      runner.run(repo, Duration.ofSeconds(30), List.of("git", "checkout", "-q", "main"));

      String stopped = freeing.reattach(repo, "ABC-1");

      assertThat(stopped).isNull();
      assertThat(
              runner
                  .run(repo, Duration.ofSeconds(30), List.of("git", "branch", "--show-current"))
                  .stdout()
                  .strip())
          .isEqualTo("main");
    }

    @Test
    void putsTheCheckoutBackWhenRecreatingTheBranchLeavesTheWorktreeUncut() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
      Path notDirectory = Files.writeString(dir.resolve("in-the-way"), "");

      assertThatThrownBy(() ->
              creation.createWorktree(
                  repo,
                  notDirectory.resolve("wt"),
                  "ABC-1",
                  "origin/main",
                  BranchStrategy.RECREATE))
          .isInstanceOf(RuntimeException.class);

      assertThat(
              runner
                  .run(repo, Duration.ofSeconds(30), List.of("git", "symbolic-ref", "-q", "HEAD"))
                  .exitCode())
          .as("the repository is on a branch, not left detached")
          .isZero();
    }

    @Test
    void reattachesRepositoryDetachedAtTheBranchTipAndReportsNothingStopped() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
      GitRepos.git(runner, repo, "switch", "-q", "--detach");

      String stopped = freeing.reattach(repo, "ABC-1");

      assertThat(stopped).isNull();
      assertThat(GitRepos.git(runner, repo, "branch", "--show-current").stdout().strip())
          .isEqualTo("ABC-1");
    }

    @Test
    void leavesDetachedRepositoryWhereItStandsWhenItIsNotAtTheBranchTip() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "checkout", "-qb", "ABC-1");
      Files.writeString(repo.resolve("f.txt"), "task work");
      GitRepos.git(runner, repo, "commit", "-qam", "work");
      GitRepos.git(runner, repo, "switch", "-q", "--detach", "HEAD~1");

      String stopped = freeing.reattach(repo, "ABC-1");

      assertThat(stopped).isNull();
      assertThat(GitRepos.git(runner, repo, "branch", "--show-current").stdout().strip()).isEmpty();
    }
  }

  @Nested
  class WorktreeRemovalScenarios {
    @Test
    void removeWorktreeReapsEveryWorktreeRootedProcessNotJustJava() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      Path wt = dir.resolve("wt");
      creation.createWorktree(repo, wt, "ABC-1", "origin/main", BranchStrategy.FRESH);
      Process rooted = new ProcessBuilder("sleep", "300").directory(wt.toFile()).start();
      try {
        disposal.removeWorktree(repo, wt, "ABC-1");

        assertThat(rooted.waitFor(5, TimeUnit.SECONDS))
            .as("a non-java process rooted in the worktree must be reaped on removal")
            .isTrue();
      } finally {
        rooted.destroyForcibly();
      }
    }

    @Test
    void removeWorktreeStopsTheContainerStackStartedInsideIt() {
      Processes runner = mock(Processes.class);
      when(runner.run(any(), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(0, "", ""));
      WorktreeContainers containers = mock(WorktreeContainers.class);
      GitCommands commands = new GitCommands(runner, _ -> java.util.Optional.empty());
      WorktreeDisposal disposal =
          new WorktreeDisposal(
              commands,
              FakeHost.machine(),
              new WorktreeRemoval(commands, mock(WorktreeProcesses.class), containers));

      disposal.removeWorktree(dir.resolve("repo"), dir.resolve("alpha-wt"), null);

      verify(containers).stop(dir.resolve("alpha-wt"));
    }

    @Test
    void deletesTheDirectoryEvenWhenGitWorktreeRemoveFails() throws Exception {
      Path repo = GitRepos.bareClone(runner, dir, "repo");
      Files.writeString(repo.resolve("f.txt"), "base");
      GitRepos.commit(runner, repo, "init");
      Path leftover = dir.resolve("leftover");
      Files.createDirectories(leftover);
      Files.writeString(leftover.resolve("junk.txt"), "x");

      disposal.removeWorktree(repo, leftover, null);

      assertThat(leftover).doesNotExist();
    }

    @Test
    void removesTheWorktreeEvenWhenTheProcessReaperIsNotInstalled() throws Exception {
      Processes runner = ScriptedProcesses.failingToStart("lsof");
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      Path worktree = dir.resolve("wt");
      creation.createWorktree(repo, worktree, "ABC-1", "origin/main", BranchStrategy.FRESH);

      disposal.removeWorktree(repo, worktree, "ABC-1");

      assertThat(worktree).doesNotExist();
    }

    @Test
    void warnsWhereGitCouldNotRemoveTheWorktreeItWasAskedTo() throws Exception {
      Path repo = GitRepos.emptyRepo(runner, dir);
      Path notWorktree = Files.createDirectories(dir.resolve("leftover"));

      try (FakeLogCapture log = new FakeLogCapture(WorktreeDisposal.class)) {
        disposal.removeWorktree(repo, notWorktree, null);

        assertThat(log.events())
            .filteredOn(event -> "git worktree remove failed".equals(event.getMessage()))
            .extracting(ILoggingEvent::getLevel)
            .containsExactly(Level.WARN);
      }
    }
  }

  @Nested
  class BranchRemovalOnRefusal {
    @Test
    void removesTheResumedWorktreeAndKeepsTheBranchWhenThePushBackIsRefused() throws Exception {
      Path repo = GitRepos.cloneWithPushedTask(runner, dir);
      GitRepos.shipRelease(runner, repo);
      GitRepos.refusePushes(runner, repo, dir);

      assertThatThrownBy(() ->
              creation.createWorktree(
                  repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("push was refused")
          .hasMessageContaining("the rebase was undone");
      assertThat(dir.resolve("wt")).doesNotExist();
      assertThat(queries.branchExists(repo, "ABC-1")).isTrue();
    }

    @Test
    void removesTheWorktreeAndTheBranchItCutWhenResumeFromOriginCannotPushBack() throws Exception {
      Path repo = GitRepos.cloneWithPushedTask(runner, dir);
      GitRepos.git(runner, repo, "branch", "-qD", "ABC-1");
      GitRepos.shipRelease(runner, repo);
      GitRepos.refusePushes(runner, repo, dir);

      assertThatThrownBy(() ->
              creation.createWorktree(
                  repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.RESUME))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("push was refused");
      assertThat(dir.resolve("wt")).doesNotExist();
      assertThat(queries.branchExists(repo, "ABC-1")).isFalse();
    }

    @Test
    void removesTheDeployWorktreeAndItsBranchWhenOneIsWaiting() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      Path deploy = dir.resolve("data/tasks/ABC-1/worktrees/repo-deploy");
      GitRepos.git(
          runner,
          repo,
          "worktree",
          "add",
          "-q",
          "-b",
          TaskBranches.deploy("ABC-1"),
          deploy.toString(),
          "origin/main");

      disposal.removeDeployWorktreeIfPresent(repo, deploy, "ABC-1");

      assertThat(deploy).doesNotExist();
      assertThat(queries.branchExists(repo, TaskBranches.deploy("ABC-1"))).isFalse();
    }

    @Test
    void warnsWhereGitCouldNotDeleteTheBranchItWasAskedTo() throws Exception {
      Path repo = GitRepos.emptyRepo(runner, dir);
      Path notWorktree = Files.createDirectories(dir.resolve("leftover"));

      try (FakeLogCapture log = new FakeLogCapture(WorktreeDisposal.class)) {
        disposal.removeWorktree(repo, notWorktree, "ABC-404");

        assertThat(log.events())
            .filteredOn(event -> "git branch delete failed".equals(event.getMessage()))
            .extracting(ILoggingEvent::getLevel)
            .containsExactly(Level.WARN);
      }
    }
  }

  @Nested
  class CutRefusals {
    @Test
    void refusesWorktreeCreationWhenTicketBranchSurvivedPreviousRun() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "branch", "ABC-1");

      assertThatThrownBy(() ->
              creation.createWorktree(
                  repo, dir.resolve("wt"), "ABC-1", "origin/main", BranchStrategy.FRESH))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("recreate")
          .hasMessageContaining("resume");
    }

    @Test
    void refusesTheWorktreeCutNamingGitsOwnWordsWhenGitFailsToAddIt() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      Processes failing =
          ScriptedProcesses.answering(
              List.of("git", "worktree", "add"),
              new Processes.Result(128, "", "fatal: invalid reference: origin/gone"));
      WorktreeCreation failingCreation = GitRepos.creation(GitRepos.commands(failing), failing);
      Path worktree = dir.resolve("wt");

      assertThatThrownBy(() ->
              failingCreation.createWorktree(
                  repo, worktree, "ABC-1", "origin/main", BranchStrategy.FRESH))
          .isInstanceOf(IllegalStateException.class)
          .hasMessage(
              "git worktree add "
                  + worktree
                  + " failed (exit 128): fatal: invalid reference: origin/gone");
      assertThat(worktree).doesNotExist();
    }

    @Test
    void failsWithItsOwnCauseAloneWhenRecreatingBranchNobodyHadCheckedOut() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.git(runner, repo, "branch", "ABC-1");
      Path notDirectory = Files.writeString(dir.resolve("in-the-way"), "");

      Throwable failure =
          catchThrowable(() ->
              creation.createWorktree(
                  repo,
                  notDirectory.resolve("wt"),
                  "ABC-1",
                  "origin/main",
                  BranchStrategy.RECREATE));

      assertThat(failure).isInstanceOf(RuntimeException.class).hasNoSuppressedExceptions();
    }
  }

  @Nested
  class UnregisteredWorktrees {
    @Test
    void unregistersWorktreeWhoseDirectoryWasDeletedByHandAndDeletesItsBranch() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");
      GitRepos.addWorktree(runner, repo, dir.resolve("wt"), "ABC-1");
      runner.run(dir, GitRepos.TIMEOUT, List.of("rm", "-rf", dir.resolve("wt").toString()));

      disposal.removeWorktree(repo, dir.resolve("wt"), "ABC-1");

      assertThat(GitRepos.git(runner, repo, "worktree", "list").stdout()).doesNotContain("wt");
      assertThat(queries.branchExists(repo, "ABC-1")).isFalse();
    }

    @Test
    void discardsTheDiffCheckoutsOfRepositoryNobodyCanNameAnyMore() throws Exception {
      Path first = DiffCheckouts.diffWorktreePaths(FakeHost.machine(), "ABC-5", "gone").getFirst();
      Path last = DiffCheckouts.diffWorktreePaths(FakeHost.machine(), "ABC-5", "gone").getLast();
      Files.createDirectories(first);
      Files.writeString(first.resolve("f.txt"), "base");
      Files.createDirectories(last);
      Files.writeString(last.resolve("f.txt"), "task");

      disposal.discardDiffWorktrees("ABC-5", "gone");

      assertThat(first).doesNotExist();
      assertThat(last).doesNotExist();
    }

    @Test
    void namesTheCommonGitDirectoryOfRepository() throws Exception {
      Path repo = GitRepos.clone(runner, dir, "repo", "base");

      Path common = reads.gitCommonDir(repo);

      assertThat(common).isEqualTo(repo.toRealPath().resolve(".git"));
    }
  }
}
