package dev.jagt.orchestrator.service.worktree.change;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class WorktreeReposUnreadableTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final WorktreeRepos repos = new WorktreeRepos(configService);
  private final TaskState task =
      TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
  private final TaskRepo repo = task.repos().getFirst();

  @BeforeEach
  void demoProjectIsConfigured() {
    when(configService.project("demo"))
        .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
  }

  @Test
  @Tag("scenario:git-trust/a-worktree-stays-unreadable")
  void warnsOnceWhereTheWorktreeStaysUnreadableAcrossReads() {
    try (FakeLogCapture log = new FakeLogCapture(WorktreeRepos.class)) {
      repos.readOrFailure(
          task,
          repo,
          _ -> {
            throw new Processes.CommandFailed("git status in /wt failed (exit 128)");
          },
          _ -> "failed");
      repos.readOrFailure(
          task,
          repo,
          _ -> {
            throw new Processes.CommandFailed("git status in /wt failed (exit 128)");
          },
          _ -> "failed");

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(event.getMessage()).isEqualTo("worktree read failed");
            assertThat(event.getKeyValuePairs())
                .extracting(pair -> pair.key + "=" + pair.value)
                .contains("path=/wt");
          });
    }
  }

  @Test
  @Tag("scenario:git-trust/a-worktree-reads-again")
  void logsOneInfoWhenTheWorktreeReadsAgainAndWarnsAgainWhenItTurnsUnreadableOnceMore() {
    try (FakeLogCapture log = new FakeLogCapture(WorktreeRepos.class)) {
      repos.readOrFailure(
          task,
          repo,
          _ -> {
            throw new Processes.CommandFailed("git status in /wt failed (exit 128)");
          },
          _ -> "failed");
      repos.readOrFailure(task, repo, _ -> "read", _ -> "failed");
      repos.readOrFailure(task, repo, _ -> "read", _ -> "failed");
      repos.readOrFailure(
          task,
          repo,
          _ -> {
            throw new Processes.CommandFailed("git status in /wt failed (exit 128)");
          },
          _ -> "failed");

      assertThat(log.events())
          .extracting(ILoggingEvent::getLevel, ILoggingEvent::getMessage)
          .containsExactly(
              tuple(Level.WARN, "worktree read failed"),
              tuple(Level.INFO, "worktree read again"),
              tuple(Level.WARN, "worktree read failed"));
    }
  }
}
