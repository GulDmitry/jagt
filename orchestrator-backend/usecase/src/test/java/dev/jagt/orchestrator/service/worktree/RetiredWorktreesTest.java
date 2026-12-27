package dev.jagt.orchestrator.service.worktree;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.service.git.Teardown;
import dev.jagt.orchestrator.service.git.WorktreeDisposal;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RetiredWorktreesTest {

  private final RepositoryReads repositoryReads = mock(RepositoryReads.class);
  private final WorktreeDisposal worktreeDisposal = mock(WorktreeDisposal.class);
  private final AgentSessions sessions = mock(AgentSessions.class);
  private final OrchestratorPaths paths = mock(OrchestratorPaths.class);

  @Nested
  class RetiredWorktreeCleanup {
    @Test
    void deletesTheWorktreeOfEveryRepositoryTheTaskWorkedIn() {
      ProjectConfig api = new ProjectConfig("/api-repo", "origin/main", "dev", List.of());
      ProjectConfig web = new ProjectConfig("/web-repo", "origin/main", "dev", List.of());

      new RetiredWorktrees(worktreeDisposal, repositoryReads, sessions, paths)
          .remove(
              "ABC-1",
              List.of(TaskRepo.of("api", "/api-wt"), TaskRepo.of("web", "/web-wt")),
              Map.of("api", api, "web", web));

      verify(worktreeDisposal)
          .removeWorktree(
              Path.of("/api-repo"), Path.of("/api-wt"), null, Teardown.of("api", "ABC-1", api));
      verify(worktreeDisposal)
          .removeWorktree(
              Path.of("/web-repo"), Path.of("/web-wt"), null, Teardown.of("web", "ABC-1", web));
    }

    @Test
    void removesTheDeployWorktreeBesideTheWorktreeTheTaskRecorded() {
      new RetiredWorktrees(worktreeDisposal, repositoryReads, sessions, paths)
          .remove(
              "ABC-1",
              List.of(TaskRepo.of("demo", "/old-data/worktrees/demo/ABC-1")),
              Map.of("demo", new ProjectConfig("/repo", "origin/main", "dev", List.of())));

      verify(worktreeDisposal)
          .removeDeployWorktreeIfPresent(
              Path.of("/repo"), Path.of("/old-data/worktrees/demo/ABC-1-deploy"), "ABC-1");
    }

    @Test
    void deletesTheThrowawayDiffCheckoutsOfTheRetiredTask() {
      new RetiredWorktrees(worktreeDisposal, repositoryReads, sessions, paths)
          .remove(
              "ABC-1",
              List.of(TaskRepo.of("demo", "/wt")),
              Map.of("demo", new ProjectConfig("/repo", "origin/main", "dev", List.of())));

      verify(worktreeDisposal).removeDiffWorktrees(Path.of("/repo"), "ABC-1", "demo");
    }

    @Test
    void removesTheDeployWorktreeAnAbandonedConflictLeftBehind() {
      when(paths.deployWorktree("demo", "ABC-1"))
          .thenReturn(Path.of("/data/tasks/ABC-1/worktrees/demo-deploy"));
      new RetiredWorktrees(worktreeDisposal, repositoryReads, sessions, paths)
          .remove(
              "ABC-1",
              List.of(TaskRepo.of("demo", "/wt")),
              Map.of("demo", new ProjectConfig("/repo", "origin/main", "dev", List.of())));

      verify(worktreeDisposal)
          .removeDeployWorktreeIfPresent(
              Path.of("/repo"), Path.of("/data/tasks/ABC-1/worktrees/demo-deploy"), "ABC-1");
    }

    @Test
    void deletesTheScratchFolderOfTaskThatNeverLeftIt(@TempDir Path root) throws Exception {
      OrchestratorPaths real =
          new OrchestratorPaths(
              OrchestratorProperties.defaults().withRoot(root.toString()), FakeHost.machine());
      Path folder = Files.createDirectories(real.scratch("ABC-1"));
      Files.writeString(folder.resolve("plan.md"), "plan");

      new RetiredWorktrees(worktreeDisposal, repositoryReads, sessions, real)
          .remove("ABC-1", List.of(TaskRepo.of(null, folder.toString())), Map.of());

      assertThat(folder).doesNotExist();
      verify(sessions).forgetWorktree(folder);
      verify(worktreeDisposal, never()).removeWorktree(any(), any(), any(), any());
    }

    @Test
    void deletesTheScratchFolderTheStateRecordsWhereAnOlderVersionCutIt(@TempDir Path root)
        throws Exception {
      OrchestratorPaths real =
          new OrchestratorPaths(
              OrchestratorProperties.defaults().withRoot(root.toString()), FakeHost.machine());
      Path folder = Files.createDirectories(root.resolve("older/scratch/ABC-1"));
      Files.writeString(folder.resolve("plan.md"), "plan");

      new RetiredWorktrees(worktreeDisposal, repositoryReads, sessions, real)
          .remove("ABC-1", List.of(TaskRepo.of(null, folder.toString())), Map.of());

      assertThat(folder).doesNotExist();
    }
  }

  @Nested
  class AgentRuntimeAndDiffs {
    @Test
    void leavesTheWorktreeOnDiskWhenItsProjectIsGoneFromConfig() {
      boolean missing =
          new RetiredWorktrees(worktreeDisposal, repositoryReads, sessions, paths)
              .remove("ABC-1", List.of(TaskRepo.of("gone", "/wt")), Map.of());

      assertThat(missing).isTrue();
      verify(worktreeDisposal, never()).removeWorktree(any(), any(), any(), any());
    }

    @Test
    void hasTheAgentRuntimeForgetTheWorktreeEvenWhenItsProjectIsGoneFromConfig() {
      new RetiredWorktrees(worktreeDisposal, repositoryReads, sessions, paths)
          .remove("ABC-1", List.of(TaskRepo.of("gone", "/wt")), Map.of());

      verify(sessions).forgetWorktree(Path.of("/wt"));
    }

    @Test
    void discardsTheDiffCheckoutsEvenWhenTheProjectIsGoneFromConfig() {
      new RetiredWorktrees(worktreeDisposal, repositoryReads, sessions, paths)
          .remove("ABC-1", List.of(TaskRepo.of("gone", "/wt")), Map.of());

      verify(worktreeDisposal).discardDiffWorktrees("ABC-1", "gone");
    }

    @Test
    void hasTheAgentRuntimeUndoWhatItWroteOutsideTheRetiredWorktree() {
      new RetiredWorktrees(worktreeDisposal, repositoryReads, sessions, paths)
          .remove(
              "ABC-1",
              List.of(TaskRepo.of("demo", "/wt")),
              Map.of("demo", new ProjectConfig("/repo", "origin/main", "dev", List.of())));

      verify(sessions).forgetWorktree(Path.of("/wt"));
    }
  }

  @Nested
  class LeavingRepositories {
    @Test
    void reportsNoMissingProjectWhereEveryRepositoryWasRemoved() {
      boolean missing =
          new RetiredWorktrees(worktreeDisposal, repositoryReads, sessions, paths)
              .remove(
                  "ABC-1",
                  List.of(TaskRepo.of("demo", "/wt")),
                  Map.of("demo", new ProjectConfig("/repo", "origin/main", "dev", List.of())));

      assertThat(missing).isFalse();
    }

    @Test
    void namesTheTrustedEntriesNoStayingRepositoryAlsoHolds() {
      TaskRepo web = TaskRepo.of("web", "/web-wt");
      TaskRepo api = TaskRepo.of("api", "/api-wt");
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.PLAN_PENDING).repos(List.of(api, web)).build();
      when(repositoryReads.gitState(List.of(Path.of("/web-wt"))))
          .thenReturn(
              Map.of("core.bare in /web/.git/config", "a1", "/shared/hooks/pre-push", "b2"));
      when(repositoryReads.gitState(List.of(Path.of("/api-wt"))))
          .thenReturn(
              Map.of("core.bare in /api/.git/config", "c3", "/shared/hooks/pre-push", "b2"));

      Set<String> own =
          new RetiredWorktrees(worktreeDisposal, repositoryReads, sessions, paths)
              .trustedOnlyBy("ABC-42", task, web);

      assertThat(own).containsExactly("core.bare in /web/.git/config");
    }

    @Test
    void namesNoEntryWhereTheLeavingCheckoutCannotBeRead() {
      TaskRepo web = TaskRepo.of("web", "/web-wt");
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.PLAN_PENDING)
              .repos(List.of(TaskRepo.of("api", "/api-wt"), web))
              .build();
      when(repositoryReads.gitState(List.of(Path.of("/web-wt"))))
          .thenThrow(new IllegalStateException("gone"));

      Set<String> own =
          new RetiredWorktrees(worktreeDisposal, repositoryReads, sessions, paths)
              .trustedOnlyBy("ABC-42", task, web);

      assertThat(own).isEmpty();
    }

    @Test
    void ignoresStayingRepositoryWithNoCheckoutWhenNamingTheLeavingOnesEntries() {
      TaskRepo web = TaskRepo.of("web", "/web-wt");
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.PLAN_PENDING)
              .repos(List.of(TaskRepo.of("api", null), web))
              .build();
      when(repositoryReads.gitState(List.of(Path.of("/web-wt"))))
          .thenReturn(Map.of("core.bare in /web/.git/config", "a1"));
      when(repositoryReads.gitState(List.of())).thenReturn(Map.of());

      Set<String> own =
          new RetiredWorktrees(worktreeDisposal, repositoryReads, sessions, paths)
              .trustedOnlyBy("ABC-42", task, web);

      assertThat(own).containsExactly("core.bare in /web/.git/config");
    }

    @Test
    void keepsFolderOutsideTheScratchRootThatStateFileNamedAsScratchFolder(@TempDir Path root)
        throws Exception {
      OrchestratorPaths real =
          new OrchestratorPaths(
              OrchestratorProperties.defaults().withRoot(root.toString()), FakeHost.machine());
      Path elsewhere = Files.createDirectories(root.resolve("elsewhere"));

      new RetiredWorktrees(worktreeDisposal, repositoryReads, sessions, real)
          .remove("ABC-1", List.of(TaskRepo.of(null, elsewhere.toString())), Map.of());

      assertThat(elsewhere).exists();
    }
  }
}
