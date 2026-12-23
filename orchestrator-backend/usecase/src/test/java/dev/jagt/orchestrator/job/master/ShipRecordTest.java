package dev.jagt.orchestrator.job.master;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.review.ReviewDrafts;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.service.worktree.change.NewToShip;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ShipRecordTest {

  private final TurnMarks turns = mock(TurnMarks.class);
  private final WorktreeChanges changes = mock(WorktreeChanges.class);
  private final ReviewDrafts drafts = mock(ReviewDrafts.class);
  private final ShipContent content = new ShipContent(changes, drafts, mock(NewToShip.class));

  @Test
  void pressRecordsTheTreeItShipped() {
    TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
    when(changes.state(task)).thenReturn(Optional.of("tree-1;"));

    new ShipRecord(turns, changes, content).pressedOn("ABC-1", task);

    verify(turns).mark("ABC-1", TurnMarks.PRESSED_SHIP, "tree-1;");
    verify(turns).shippedOn("ABC-1", "tree-1;");
  }

  @Test
  void readsTheTreeOnceSoWhatItMarksIsWhatItShipped() {
    TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
    when(changes.state(task)).thenReturn(Optional.of("tree-1;"));

    new ShipRecord(turns, changes, content).pressedOn("ABC-1", task);

    verify(changes, times(1)).state(task);
  }

  @Test
  void treeGitCouldNotReadLeavesNoMark() {
    TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
    when(changes.state(task)).thenReturn(Optional.empty());

    new ShipRecord(turns, changes, content).pressedOn("ABC-1", task);

    verifyNoInteractions(turns);
  }

  @Test
  void pressWithDraftsRecordsThemBesideTheTreeButShipsTheTreeAlone() {
    TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
    when(changes.state(task)).thenReturn(Optional.of("tree-1;"));
    when(drafts.unspentDigest(task)).thenReturn(Optional.of("d1"));

    new ShipRecord(turns, changes, content).pressedOn("ABC-1", task);

    verify(turns).mark("ABC-1", TurnMarks.PRESSED_SHIP, "tree-1;|drafts:d1");
    verify(turns).shippedOn("ABC-1", "tree-1;");
  }
}
