package dev.jagt.orchestrator.service.worktree.change;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ProtectedPathsTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final ProtectedPaths protectedPaths = new ProtectedPaths(configService);
  private final TaskState task =
      TaskStateBuilder.of("api", "/wt/api", TaskStatus.IN_PROGRESS)
          .repos(List.of(TaskRepo.of("api", "/wt/api"), TaskRepo.of("web", "/wt/web")))
          .build();

  @BeforeEach
  void onlyWebProtectsItsCiFolder() {
    when(configService.project("api"))
        .thenReturn(new ProjectConfig("/repo/api", "origin/main", "dev", List.of()));
    when(configService.project("web"))
        .thenReturn(
            new ProjectConfig(
                new ProjectConfig.Repository(
                    "/repo/web", List.of(), null, List.of(), List.of("ci/**"), null, null, null),
                new ProjectConfig.Branches("origin/main", "dev", null),
                ProjectConfig.CodeHost.defaults(),
                new ProjectConfig.Verify(List.of(), null, List.of()),
                ProjectConfig.Setup.NONE));
  }

  @ParameterizedTest
  @ValueSource(strings = {"/wt/web/ci/lint.yml", "/wt/web/src/../ci/lint.yml"})
  void refusesAWriteToAProtectedPathNamingTheKeyOfItsProject(String file) {
    Optional<String> refusal = protectedPaths.refusal(task, file);

    assertThat(refusal)
        .get()
        .asString()
        .contains("orchestrator.projects.web.protectedPaths")
        .contains("ci/lint.yml");
  }

  @Test
  void refusesNothingInTheRepositoryWhoseProjectProtectsNothing() {
    Optional<String> refusal = protectedPaths.refusal(task, "/wt/api/ci/lint.yml");

    assertThat(refusal).isEmpty();
  }

  @Test
  void refusesNothingOnAPathNoGlobNames() {
    Optional<String> refusal = protectedPaths.refusal(task, "/wt/web/src/Foo.java");

    assertThat(refusal).isEmpty();
  }

  @Test
  void refusesNothingOnAFileNamedByNobody() {
    Optional<String> refusal = protectedPaths.refusal(task, null);

    assertThat(refusal).isEmpty();
  }

  @Test
  void refusesNothingWhereTheTasksProjectIsNotConfigured() {
    when(configService.project("web")).thenThrow(new IllegalArgumentException("no project web"));

    Optional<String> refusal = protectedPaths.refusal(task, "/wt/web/ci/lint.yml");

    assertThat(refusal).isEmpty();
  }
}
