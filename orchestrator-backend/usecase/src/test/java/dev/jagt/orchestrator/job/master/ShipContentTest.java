package dev.jagt.orchestrator.job.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.review.ReviewDrafts;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.service.worktree.change.NewToShip;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ShipContentTest {

  private final WorktreeChanges changes = mock(WorktreeChanges.class);
  private final ReviewDrafts drafts = mock(ReviewDrafts.class);
  private final ShipContent content = new ShipContent(changes, drafts, mock(NewToShip.class));

  @Test
  void shipPressedOnThisVeryTreeHasShippedAsItStands() {
    TaskState task =
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .build()
            .withWork(w -> w.withTurn(Turn.none().withMark(TurnMarks.PRESSED_SHIP, "tree-1;")));
    when(changes.state(task)).thenReturn(Optional.of("tree-1;"));

    assertThat(content.shippedAsItStands(task)).isTrue();
  }

  @Test
  void theSameTreeAndTheSameDraftsHaveShippedAsTheyStand() {
    TaskState task =
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .build()
            .withWork(
                w -> w.withTurn(Turn.none().withMark(TurnMarks.PRESSED_SHIP, "tree-1;|drafts:d1")));
    when(drafts.unspentDigest(task)).thenReturn(Optional.of("d1"));
    when(changes.state(task)).thenReturn(Optional.of("tree-1;"));

    assertThat(content.shippedAsItStands(task)).isTrue();
  }

  @Test
  void treeChangedSinceTheLastPressHasNotShippedAsItStands() {
    TaskState task =
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .build()
            .withWork(w -> w.withTurn(Turn.none().withMark(TurnMarks.PRESSED_SHIP, "tree-1;")));
    when(changes.state(task)).thenReturn(Optional.of("tree-2;"));

    assertThat(content.shippedAsItStands(task)).isFalse();
  }

  @Test
  void newDraftsOnTheSameTreeHaveNotShippedAsTheyStand() {
    TaskState task =
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .build()
            .withWork(w -> w.withTurn(Turn.none().withMark(TurnMarks.PRESSED_SHIP, "tree-1;")));
    when(drafts.unspentDigest(task)).thenReturn(Optional.of("d2"));
    when(changes.state(task)).thenReturn(Optional.of("tree-1;"));

    assertThat(content.shippedAsItStands(task)).isFalse();
  }

  @Test
  void treeGitCouldNotReadHasNotShippedAsItStands() {
    TaskState task =
        TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
            .build()
            .withWork(w -> w.withTurn(Turn.none().withMark(TurnMarks.PRESSED_SHIP, "tree-1;")));
    when(changes.state(task)).thenReturn(Optional.empty());

    assertThat(content.shippedAsItStands(task)).isFalse();
  }
}
