package dev.jagt.orchestrator.job.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.worktree.change.KeptPaths;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class HumanPathsTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final WorktreeDiffs changes = mock(WorktreeDiffs.class);
  private final TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED).build();
  private final HumanPaths humanPaths = new HumanPaths(new KeptPaths(configService, changes));

  @Test
  void readsNoPathWhereTheProjectKeepsNone() {
    when(configService.project("demo"))
        .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));

    Optional<String> touched = humanPaths.touched(task);

    assertThat(touched).isEmpty();
    verifyNoInteractions(changes);
  }

  @Test
  void keepsTheStepWithTheHumanWhereOneRepositoryOfTheTaskNamesNoProject() {
    TaskState unnamed =
        TaskStateBuilder.of(null, null, TaskStatus.REVIEWED)
            .repos(List.of(TaskRepo.of(null, "/wt")))
            .build();

    Optional<String> touched = humanPaths.touched(unnamed);

    assertThat(touched).contains(KeptPaths.UNREAD);
  }

  @Test
  void keepsTheStepWithTheHumanWhereTheTaskNamesProjectNobodyConfigured() {
    when(configService.project("demo")).thenThrow(new IllegalArgumentException("no project demo"));

    Optional<String> touched = humanPaths.touched(task);

    assertThat(touched).contains(KeptPaths.UNREAD);
  }

  @Nested
  class WhereTheProjectKeepsPaths {

    @BeforeEach
    void theProjectKeepsAuthPathsForTheHuman() {
      when(configService.project("demo"))
          .thenReturn(
              new ProjectConfig(
                  new ProjectConfig.Repository(
                      "/repo",
                      List.of(),
                      null,
                      List.of("**/auth/**"),
                      List.of(),
                      null,
                      null,
                      null),
                  new ProjectConfig.Branches("origin/main", "dev", null),
                  ProjectConfig.CodeHost.defaults(),
                  new ProjectConfig.Verify(List.of(), null),
                  new ProjectConfig.Setup(List.of(), null, List.of(), List.of(), null)));
    }

    @Test
    void namesTheFirstChangedPathTheProjectKeepsForTheHuman() {
      when(changes.paths(task))
          .thenReturn(Optional.of(Map.of("demo", List.of("README.md", "src/auth/Login.java"))));

      Optional<String> touched = humanPaths.touched(task);

      assertThat(touched).contains("demo/src/auth/Login.java");
    }

    @Test
    void namesNothingWhereNoChangedPathIsKept() {
      when(changes.paths(task)).thenReturn(Optional.of(Map.of("demo", List.of("README.md"))));

      Optional<String> touched = humanPaths.touched(task);

      assertThat(touched).isEmpty();
    }

    @Test
    void keepsTheStepWithTheHumanWhereTheChangedPathsCouldNotBeRead() {
      when(changes.paths(task)).thenReturn(Optional.empty());

      Optional<String> touched = humanPaths.touched(task);

      assertThat(touched).contains(KeptPaths.UNREAD);
    }
  }
}
