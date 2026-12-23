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

class UncommittedWorkTest {

  private final WorktreeChanges changes = mock(WorktreeChanges.class);
  private final UncommittedWork uncommittedWork = new UncommittedWork(changes);
  private final TaskState task =
      TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
          .repos(List.of(TaskRepo.of("demo", "/wt"), TaskRepo.of("web", "/wt-web")))
          .build();

  static Stream<RepoChange> uncommittedChanges() {
    return Stream.of(
        repoChange("web").withTrackedChanged(true).build(),
        repoChange("web").withUntracked(true).build());
  }

  @ParameterizedTest
  @MethodSource("uncommittedChanges")
  void holdsWhereOneOfSeveralRepositoriesHasAnUncommittedChange(RepoChange uncommitted) {
    when(changes.snapshot(task))
        .thenReturn(Map.of("demo", repoChange("demo").build(), "web", uncommitted));

    assertThat(uncommittedWork.any(task)).isTrue();
  }

  @Test
  void doesNotHoldWhereOnlyCommittedWorkRemains() {
    when(changes.snapshot(task))
        .thenReturn(
            Map.of(
                "demo",
                repoChange("demo").withAheadOfTarget(true).withUnpublished(true).build(),
                "web",
                repoChange("web").build()));

    assertThat(uncommittedWork.any(task)).isFalse();
  }

  @Test
  void doesNotHoldWhereTheOnlyOtherRepositoryCannotBeRead() {
    when(changes.snapshot(task))
        .thenReturn(
            Map.of("demo", repoChange("demo").build(), "web", repoChange("web").unreadable()));

    assertThat(uncommittedWork.any(task)).isFalse();
  }
}
