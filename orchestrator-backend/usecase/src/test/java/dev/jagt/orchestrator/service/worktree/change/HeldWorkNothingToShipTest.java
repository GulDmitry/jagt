package dev.jagt.orchestrator.service.worktree.change;

import static dev.jagt.orchestrator.service.TestRepoChangeBuilder.repoChange;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.RepoChange;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class HeldWorkNothingToShipTest {

  private final WorktreeChanges changes = mock(WorktreeChanges.class);
  private final HeldWork heldWork = new HeldWork(changes);
  private final TaskState twoRepositories =
      TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
          .repos(List.of(TaskRepo.of("demo", "/wt"), TaskRepo.of("web", "/wt-web")))
          .build();

  static Stream<RepoChange> changesHoldingWork() {
    return Stream.of(
        repoChange("web").withTrackedChanged(true).build(),
        repoChange("web").withUntracked(true).build(),
        repoChange("web").withAheadOfTarget(true).build(),
        repoChange("web").unreadable());
  }

  @Test
  void holdsWhereNoRepositoryHoldsWorkAndNoRequestIsOpen() {
    TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
    when(changes.snapshot(task)).thenReturn(Map.of("demo", repoChange("demo").build()));

    assertThat(heldWork.nothingToShip(task)).isTrue();
  }

  @ParameterizedTest
  @MethodSource("changesHoldingWork")
  void doesNotHoldWhereOneOfSeveralRepositoriesHoldsWorkOrCannotBeRead(RepoChange web) {
    when(changes.snapshot(twoRepositories))
        .thenReturn(Map.of("demo", repoChange("demo").build(), "web", web));

    assertThat(heldWork.nothingToShip(twoRepositories)).isFalse();
  }

  @Test
  void doesNotHoldWhereRepositoryHasRequestOpen() {
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
            .repos(List.of(TaskRepo.of("demo", "/wt").withMrUrl("http://mr/1")))
            .build();

    assertThat(heldWork.nothingToShip(task)).isFalse();
  }

  @Test
  void doesNotHoldForTaskStillPlanningInItsScratchFolder() {
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.IN_PROGRESS)
            .repos(List.of(TaskRepo.of(null, "/scratch/ABC-1")))
            .build();

    assertThat(heldWork.nothingToShip(task)).isFalse();
  }
}
