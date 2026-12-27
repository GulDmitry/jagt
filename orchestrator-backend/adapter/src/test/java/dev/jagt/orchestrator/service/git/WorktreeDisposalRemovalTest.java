package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.worktree.WorktreeContainers;
import dev.jagt.orchestrator.port.worktree.WorktreeProcesses;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.testing.FakeHost;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorktreeDisposalRemovalTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final GitCommands commands = GitServicesModel.commands(runner);
  private final WorktreeCreation creation = GitServicesModel.creation(commands, runner);
  private final WorktreeDisposal disposal = GitServicesModel.disposal(commands, runner);
  private final Teardown noTeardown =
      new Teardown("api", "ABC-1", List.of(), Duration.ofMinutes(1));

  @Test
  void removeWorktreeReapsEveryWorktreeRootedProcessNotJustJava() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    Path wt = dir.resolve("wt");
    creation.createWorktree(repo, wt, "ABC-1", "origin/main", BranchStrategy.FRESH);
    Process rooted = new ProcessBuilder("sleep", "300").directory(wt.toFile()).start();
    try {
      disposal.removeWorktree(repo, wt, "ABC-1", noTeardown);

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
    GitCommands commands =
        new GitCommands(
            runner, _ -> java.util.Optional.empty(), new TransportReach(new ReachLedger(), runner));
    WorktreeDisposal disposal =
        new WorktreeDisposal(
            commands,
            FakeHost.machine(),
            new WorktreeRemoval(commands, mock(WorktreeProcesses.class), containers),
            new WorktreeTeardown(new WorktreeCommand(runner)));

    disposal.removeWorktree(dir.resolve("repo"), dir.resolve("alpha-wt"), null, noTeardown);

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

    disposal.removeWorktree(repo, leftover, null, noTeardown);

    assertThat(leftover).doesNotExist();
  }

  @Test
  void removesTheWorktreeEvenWhenTheProcessReaperIsNotInstalled() throws Exception {
    Processes runner = ScriptedProcesses.failingToStart("lsof");
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    Path worktree = dir.resolve("wt");
    creation.createWorktree(repo, worktree, "ABC-1", "origin/main", BranchStrategy.FRESH);

    disposal.removeWorktree(repo, worktree, "ABC-1", noTeardown);

    assertThat(worktree).doesNotExist();
  }

  @Test
  void warnsWhereGitCouldNotRemoveTheWorktreeItWasAskedTo() throws Exception {
    Path repo = GitRepos.emptyRepo(runner, dir);
    Path notWorktree = Files.createDirectories(dir.resolve("leftover"));

    try (FakeLogCapture log = new FakeLogCapture(WorktreeDisposal.class)) {
      disposal.removeWorktree(repo, notWorktree, null, noTeardown);

      assertThat(log.events())
          .filteredOn(event -> "git worktree remove failed".equals(event.getMessage()))
          .extracting(ILoggingEvent::getLevel)
          .containsExactly(Level.WARN);
    }
  }
}
