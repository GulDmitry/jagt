package dev.jagt.orchestrator.service.worktree;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.TestProjectConfigBuilder;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.service.git.Teardown;
import dev.jagt.orchestrator.service.git.WorktreeDisposal;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.ProjectConfig.Setup.Dependencies;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class RetiredWorktreesTeardownTest {

  private final WorktreeDisposal worktreeDisposal = mock(WorktreeDisposal.class);

  @Test
  @Tag("scenario:platform/a-teardown-command")
  void handsTheProjectsTeardownCommandAndItsSetupMinutesToTheRemoval() {
    ProjectConfig api =
        TestProjectConfigBuilder.projectConfig()
            .withPath("/api-repo")
            .withSetup(
                new ProjectConfig.Setup(
                    List.of(),
                    5,
                    List.of(),
                    List.of(),
                    null,
                    Dependencies.NONE,
                    List.of("down", "-v"),
                    null))
            .build();

    new RetiredWorktrees(
            worktreeDisposal,
            mock(RepositoryReads.class),
            mock(AgentSessions.class),
            mock(OrchestratorPaths.class))
        .remove("ABC-1", List.of(TaskRepo.of("api", "/api-wt")), Map.of("api", api));

    verify(worktreeDisposal)
        .removeWorktree(
            Path.of("/api-repo"),
            Path.of("/api-wt"),
            null,
            new Teardown("api", "ABC-1", List.of("down", "-v"), Duration.ofMinutes(5)));
  }
}
