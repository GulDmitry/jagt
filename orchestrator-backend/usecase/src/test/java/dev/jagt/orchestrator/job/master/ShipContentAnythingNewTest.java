package dev.jagt.orchestrator.job.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.review.ReviewDrafts;
import dev.jagt.orchestrator.service.worktree.change.NewToShip;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ShipContentAnythingNewTest {

  private final NewToShip newToShip = mock(NewToShip.class);
  private final ShipContent content =
      new ShipContent(mock(WorktreeChanges.class), mock(ReviewDrafts.class), newToShip);

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  void anythingNewIsWhatTheNewToShipReadSaysOfTheTask(boolean held) {
    TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
    when(newToShip.holds(task)).thenReturn(held);

    assertThat(content.anythingNew(task)).isEqualTo(held);
  }
}
