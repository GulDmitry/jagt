package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorktreeTeardownTest {

  @TempDir private Path dir;
  private final Processes processes = mock(Processes.class);
  private final WorktreeTeardown teardown = new WorktreeTeardown(new WorktreeCommand(processes));

  @Test
  @Tag("scenario:platform/a-teardown-command")
  void runsTheCommandInTheWorktreeWithBranchAndWorktreeFilledWithinItsLimit() throws Exception {
    Path worktree = Files.createDirectories(dir.resolve("ABC-1-api"));
    when(processes.run(any(), any(), anyList())).thenReturn(new Processes.Result(0, "", ""));

    teardown.run(
        new Teardown(
            "api", "ABC-1", List.of("down", "{branch}", "{worktree}"), Duration.ofMinutes(7)),
        worktree);

    verify(processes)
        .run(worktree, Duration.ofMinutes(7), List.of("down", "ABC-1", worktree.toString()));
  }

  @Test
  void runsNothingWhereTheRepositoryNamesNoTeardownCommand() throws Exception {
    Path worktree = Files.createDirectories(dir.resolve("ABC-1-api"));

    teardown.run(new Teardown("api", "ABC-1", List.of(), Duration.ofMinutes(1)), worktree);

    verifyNoInteractions(processes);
  }

  @Test
  void runsNothingWhereTheWorktreeDirectoryIsAlreadyGone() {
    teardown.run(
        new Teardown("api", "ABC-1", List.of("down"), Duration.ofMinutes(1)), dir.resolve("gone"));

    verifyNoInteractions(processes);
  }

  @Test
  @Tag("scenario:platform/a-teardown-that-fails")
  void warnsNamingProjectTaskAndCauseWhereTheCommandPassesItsLimit() throws Exception {
    Path worktree = Files.createDirectories(dir.resolve("ABC-1-api"));
    when(processes.run(any(), any(), anyList()))
        .thenThrow(new IllegalStateException("Command timed out after PT1M: down"));

    try (FakeLogCapture log = new FakeLogCapture(WorktreeTeardown.class)) {
      teardown.run(new Teardown("api", "ABC-1", List.of("down"), Duration.ofMinutes(1)), worktree);

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(event.getKeyValuePairs())
                .extracting(pair -> pair.key + "=" + pair.value)
                .contains("project=api", "task=ABC-1")
                .anyMatch(pair -> pair.startsWith("cause=did not finish: Command timed out"));
          });
    }
  }
}
