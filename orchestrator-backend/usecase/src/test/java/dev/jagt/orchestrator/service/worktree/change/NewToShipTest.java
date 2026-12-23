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

class NewToShipTest {

  private final WorktreeChanges changes = mock(WorktreeChanges.class);
  private final NewToShip newToShip = new NewToShip(changes);
  private final TaskState unrequested =
      TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
  private final TaskState mergedByHost =
      TaskStateBuilder.of(null, null, TaskStatus.REVIEWED)
          .repos(List.of(TaskRepo.of("demo", "/wt").withMrUrl("http://mr/demo").withMergedByHost()))
          .build();

  static Stream<RepoChange> changesNoRequestCarriesYet() {
    return Stream.of(
        repoChange("demo").withTrackedChanged(true).build(),
        repoChange("demo").withUntracked(true).build(),
        repoChange("demo").withUnpublished(true).build(),
        repoChange("demo").unreadable());
  }

  @ParameterizedTest
  @MethodSource("changesNoRequestCarriesYet")
  void owesAShipWhereARepositoryHoldsWorkNoRequestCarriesYet(RepoChange change) {
    when(changes.snapshot(unrequested)).thenReturn(Map.of("demo", change));

    assertThat(newToShip.holds(unrequested)).isTrue();
  }

  @Test
  void owesNothingWhereNoRepositoryHoldsWork() {
    when(changes.snapshot(unrequested)).thenReturn(Map.of("demo", repoChange("demo").build()));

    assertThat(newToShip.holds(unrequested)).isFalse();
  }

  @Test
  void owesNothingWhereOpenRequestsBranchIsPushedAndOnlyAheadOfItsTarget() {
    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
            .repos(List.of(TaskRepo.of("demo", "/wt").withMrUrl("http://mr/demo")))
            .build();
    when(changes.snapshot(task))
        .thenReturn(Map.of("demo", repoChange("demo").withAheadOfTarget(true).build()));

    assertThat(newToShip.holds(task)).isFalse();
  }

  @Test
  void owesNothingWhereMergedRequestsWorktreeIsOnlyOffItsPushedTip() {
    when(changes.snapshot(mergedByHost))
        .thenReturn(Map.of("demo", repoChange("demo").withUnpublished(true).build()));

    assertThat(newToShip.holds(mergedByHost)).isFalse();
  }

  @Test
  void owesAShipWhereMergedRequestsWorktreeHoldsOneCommitBeyondItsTarget() {
    when(changes.snapshot(mergedByHost))
        .thenReturn(Map.of("demo", repoChange("demo").withAheadOfTarget(true).build()));

    assertThat(newToShip.holds(mergedByHost)).isTrue();
  }

  @Test
  void owesAShipWhereMergedRequestsWorktreeCannotBeRead() {
    when(changes.snapshot(mergedByHost))
        .thenReturn(Map.of("demo", repoChange("demo").unreadable()));

    assertThat(newToShip.holds(mergedByHost)).isTrue();
  }
}
