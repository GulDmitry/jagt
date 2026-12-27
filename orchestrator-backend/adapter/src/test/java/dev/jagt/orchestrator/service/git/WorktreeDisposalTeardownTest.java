package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorktreeDisposalTeardownTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final GitCommands commands = GitServicesModel.commands(runner);
  private final WorktreeCreation creation = GitServicesModel.creation(commands, runner);
  private final WorktreeDisposal disposal = GitServicesModel.disposal(commands, runner);

  @Test
  @Tag("scenario:platform/a-teardown-command")
  void runsTheTeardownCommandInTheWorktreeBeforeItIsRemoved() throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    Path worktree = dir.resolve("wt");
    creation.createWorktree(repo, worktree, "ABC-1", "origin/main", BranchStrategy.FRESH);
    Teardown teardown =
        new Teardown(
            "api",
            "ABC-1",
            List.of("sh", "-c", "ls -a > ../teardown-saw.txt"),
            Duration.ofMinutes(1));

    disposal.removeWorktree(repo, worktree, "ABC-1", teardown);

    assertThat(Files.readString(dir.resolve("teardown-saw.txt"))).contains(".git");
    assertThat(worktree).doesNotExist();
  }

  @Test
  @Tag("scenario:platform/a-leftover-directory")
  void runsTheTeardownCommandInLeftoverDirectoryAndLeavesItForTheCutToClear() throws Exception {
    Path leftover = Files.createDirectories(dir.resolve("left"));
    Files.writeString(leftover.resolve("compose.yml"), "services: {}");
    Teardown teardown =
        new Teardown(
            "api", "ABC-1", List.of("sh", "-c", "ls > ../leftover-saw.txt"), Duration.ofMinutes(1));

    disposal.teardownLeftover(teardown, leftover);

    assertThat(Files.readString(dir.resolve("leftover-saw.txt"))).contains("compose.yml");
    assertThat(leftover).exists();
  }

  @Test
  @Tag("scenario:platform/a-teardown-that-fails")
  void removesTheWorktreeAndWarnsNamingProjectTaskAndCauseWhereTheTeardownExitsNonZero()
      throws Exception {
    Path repo = GitRepos.clone(runner, dir, "repo", "base");
    Path worktree = dir.resolve("wt");
    creation.createWorktree(repo, worktree, "ABC-1", "origin/main", BranchStrategy.FRESH);
    Teardown teardown =
        new Teardown("api", "ABC-1", List.of("sh", "-c", "exit 3"), Duration.ofMinutes(1));

    try (FakeLogCapture log = new FakeLogCapture(WorktreeTeardown.class)) {
      disposal.removeWorktree(repo, worktree, "ABC-1", teardown);

      assertThat(worktree).doesNotExist();
      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(event.getKeyValuePairs())
                .extracting(pair -> pair.key + "=" + pair.value)
                .contains("project=api", "task=ABC-1")
                .anyMatch(pair -> pair.startsWith("cause=exited 3"));
          });
    }
  }
}
