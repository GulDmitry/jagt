package dev.jagt.orchestrator.service.worktree.change;

import static dev.jagt.orchestrator.service.TestProjectConfigBuilder.projectConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import org.junit.jupiter.api.Test;

class NothingToShipTest {

  private final WorktreeChanges changes = mock(WorktreeChanges.class);
  private final ConfigService configService = mock(ConfigService.class);
  private final NothingToShip nothingToShip = new NothingToShip(changes, configService);

  @Test
  void holdsWhereNoRepositoryHoldsWorkAndNoRequestIsOpen() {
    when(configService.project("demo")).thenReturn(projectConfig().build());
    TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();

    assertThat(nothingToShip.holds(task)).isTrue();
  }

  @Test
  void doesNotHoldWhereOneOfSeveralRepositoriesHoldsWork() {
    when(configService.project("demo")).thenReturn(projectConfig().build());
    when(configService.project("web")).thenReturn(projectConfig().build());
    when(changes.holdsWork("web", "/wt-web", "main")).thenReturn(true);
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
            .repos(List.of(TaskRepo.of("demo", "/wt"), TaskRepo.of("web", "/wt-web")))
            .build();

    assertThat(nothingToShip.holds(task)).isFalse();
  }

  @Test
  void doesNotHoldWhereRepositoryHasRequestOpen() {
    when(configService.project("demo")).thenReturn(projectConfig().build());
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
            .repos(List.of(TaskRepo.of("demo", "/wt").withMrUrl("http://mr/1")))
            .build();

    assertThat(nothingToShip.holds(task)).isFalse();
  }

  @Test
  void doesNotHoldForTaskStillPlanningInItsScratchFolder() {
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.IN_PROGRESS)
            .repos(List.of(TaskRepo.of(null, "/scratch/ABC-1")))
            .build();

    assertThat(nothingToShip.holds(task)).isFalse();
  }
}
