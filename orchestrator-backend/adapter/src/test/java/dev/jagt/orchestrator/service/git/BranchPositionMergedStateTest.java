package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.agent.role.SharedKnowledgeFiles;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.OriginContext;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BranchPositionMergedStateTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final GitCommands commands = GitServicesModel.commands(runner);
  private final SharedKnowledgeFiles agent = new SharedKnowledgeFiles();
  private final BranchPosition branchPosition = new BranchPosition(commands);

  @Test
  void readsBranchMergedByMergeCommitAsMerged() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-q", "-b", "ABC-42");
    Files.writeString(repo.resolve("g.txt"), "work");
    GitRepos.commit(runner, repo, "work");
    GitRepos.git(runner, repo, "checkout", "-q", "main");
    GitRepos.git(runner, repo, "merge", "-q", "--no-ff", "-m", "Merge ABC-42", "ABC-42");
    GitRepos.git(runner, repo, "push", "-q", "origin", "main");
    GitRepos.git(runner, repo, "checkout", "-q", "ABC-42");

    assertThat(branchPosition.mergedIntoTarget(repo, repo, "main")).isTrue();
  }

  @Test
  void readsBranchWithCommitsTheTargetLacksAsNotMerged() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-q", "-b", "ABC-42");
    Files.writeString(repo.resolve("g.txt"), "work");
    GitRepos.commit(runner, repo, "work");

    assertThat(branchPosition.mergedIntoTarget(repo, repo, "main")).isFalse();
  }

  @Test
  void readsBranchThatNeverDivergedAsNotMerged() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    GitRepos.git(runner, repo, "checkout", "-q", "-b", "ABC-42");
    GitRepos.git(runner, repo, "checkout", "-q", "main");
    Files.writeString(repo.resolve("g.txt"), "later");
    GitRepos.commit(runner, repo, "later");
    GitRepos.git(runner, repo, "push", "-q", "origin", "main");
    GitRepos.git(runner, repo, "checkout", "-q", "ABC-42");

    assertThat(branchPosition.mergedIntoTarget(repo, repo, "main")).isFalse();
  }

  @Test
  void failsToReadMergedWhenTheTargetCannotBeFetched() throws Exception {
    Path repo = dir.resolve("repo");
    GitRepos.git(runner, dir, "init", "-q", "-b", "main", repo.toString());
    Files.writeString(repo.resolve("f.txt"), "base");
    GitRepos.commit(runner, repo, "init");

    assertThatThrownBy(() -> branchPosition.mergedIntoTarget(repo, repo, "main"))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void failsTheCommitReadNamingGitsOwnWordsWhenGitLogExitsNonZero() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    Processes failing =
        ScriptedProcesses.answering(
            List.of("git", "log"), new Processes.Result(128, "", "fatal: bad revision"));
    DiffReads failingReads =
        new DiffReads(GitServicesModel.commands(failing), agent, new BoundedGit(failing));

    assertThatThrownBy(() -> failingReads.commitsSince(repo, repo, "origin/main"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("git log in " + repo + " failed (exit 128): fatal: bad revision");
  }

  @Test
  void fetchesTheTargetOnceForTwoTasksOfOneRepositoryInOneSweep() throws Exception {
    Processes runner = spy(new ProcessRunner(new ChildProcesses()));
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    BranchPosition branchPosition = new BranchPosition(GitServicesModel.commands(runner));

    try (OriginContext.Scope _ = SweepFetches.create().open()) {
      branchPosition.mergedIntoTarget(repo, repo, "main");
      branchPosition.mergedIntoTarget(repo, repo, "main");
    }

    verify(runner, times(1)).run(any(), any(), argThat(command -> command.contains("fetch")));
  }
}
