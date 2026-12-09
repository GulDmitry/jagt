package dev.jagt.orchestrator.service.repo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.TestProjectConfigBuilder;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HostlessShipsTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final WorktreeChanges changes = mock(WorktreeChanges.class);
  private final HostlessShips ships = new HostlessShips(configService, changes);
  private final ProjectConfig hostless =
      TestProjectConfigBuilder.projectConfig().withBaseBranch("main").withCodeHost("none").build();
  private final ProjectConfig hosted = new ProjectConfig("/repo", "origin/main", "dev", List.of());

  @Test
  void standsWhereEveryRepositoryHasNoCodeHostAndNothingIsLeftUnpublished() {
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
            .repos(List.of(TaskRepo.of("api", "/wt-api"), TaskRepo.of("web", "/wt-web")))
            .build();
    when(configService.load())
        .thenReturn(ConfigFile.defaults().withProjects(Map.of("api", hostless, "web", hostless)));
    when(changes.anythingNewToShip(task)).thenReturn(false);

    assertThat(ships.stands(task)).isTrue();
  }

  @Test
  void doesNotStandWhereWorkIsLeftUnpublished() {
    TaskState task = TaskStateBuilder.of("api", "/wt-api", TaskStatus.REVIEW_PENDING).build();
    when(configService.load())
        .thenReturn(ConfigFile.defaults().withProjects(Map.of("api", hostless)));
    when(changes.anythingNewToShip(task)).thenReturn(true);

    assertThat(ships.stands(task)).isFalse();
  }

  @Test
  void doesNotStandWhereOneRepositoryHasCodeHost() {
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
            .repos(List.of(TaskRepo.of("api", "/wt-api"), TaskRepo.of("web", "/wt-web")))
            .build();
    when(configService.load())
        .thenReturn(ConfigFile.defaults().withProjects(Map.of("api", hosted, "web", hostless)));
    when(changes.anythingNewToShip(task)).thenReturn(false);

    assertThat(ships.stands(task)).isFalse();
  }

  @Test
  void doesNotStandOnceTheAgentWorksOnTheTaskAgain() {
    TaskState task = TaskStateBuilder.of("api", "/wt-api", TaskStatus.IN_PROGRESS).build();
    when(configService.load())
        .thenReturn(ConfigFile.defaults().withProjects(Map.of("api", hostless)));
    when(changes.anythingNewToShip(task)).thenReturn(false);

    assertThat(ships.stands(task)).isFalse();
  }

  @Test
  void doesNotStandWhereTheConfigurationNowGivesTheRepositoryCodeHost() {
    TaskState task = TaskStateBuilder.of("api", "/wt-api", TaskStatus.REVIEW_PENDING).build();
    when(configService.load())
        .thenReturn(ConfigFile.defaults().withProjects(Map.of("api", hosted)));
    when(changes.anythingNewToShip(task)).thenReturn(false);

    assertThat(ships.stands(task)).isFalse();
  }
}
