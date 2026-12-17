package dev.jagt.orchestrator.job.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.UnansweredFindings;
import dev.jagt.orchestrator.service.master.ShipResult;
import dev.jagt.orchestrator.service.review.ReviewDrafts;
import dev.jagt.orchestrator.service.review.UnknownAuthors;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class ShipDueTest {

  private final WorktreeChanges changes = mock(WorktreeChanges.class);
  private final ReviewDrafts drafts = mock(ReviewDrafts.class);
  private final TaskStops stops = mock(TaskStops.class);
  private final UnansweredFindings findings = mock(UnansweredFindings.class);
  private final UnknownAuthors authors = mock(UnknownAuthors.class);

  @Nested
  class HandBackDue {
    @Test
    void isDueForHandBackCarryingNewWork() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
      when(changes.anythingNewToShip(task)).thenReturn(true);
      when(stops.mayShip("ABC-42")).thenReturn(true);

      assertThat(
              new ShipDue(drafts, stops, new ShipContent(changes, drafts), findings, authors)
                  .notDueBecause("ABC-42", task))
          .isEmpty();
    }

    @Test
    void isDueForHandBackWhoseBranchIsUnchangedButDraftsReplies() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
      when(drafts.drafted(task)).thenReturn(true);
      when(stops.mayShip("ABC-42")).thenReturn(true);

      assertThat(
              new ShipDue(drafts, stops, new ShipContent(changes, drafts), findings, authors)
                  .notDueBecause("ABC-42", task))
          .isEmpty();
    }

    @Test
    void treeChangedSinceTheLastPressIsDue() {
      TaskState task =
          TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
              .build()
              .withWork(w -> w.withTurn(Turn.none().withMark(TurnMarks.PRESSED_SHIP, "tree-1;")));
      when(changes.anythingNewToShip(task)).thenReturn(true);
      when(changes.state(task)).thenReturn(Optional.of("tree-2;"));
      when(stops.mayShip("ABC-42")).thenReturn(true);

      assertThat(
              new ShipDue(drafts, stops, new ShipContent(changes, drafts), findings, authors)
                  .notDueBecause("ABC-42", task))
          .isEmpty();
    }

    @Test
    void roundAnsweredByNewDraftsOnTheSameTreeIsDueAgain() {
      TaskState task =
          TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
              .build()
              .withWork(w -> w.withTurn(Turn.none().withMark(TurnMarks.PRESSED_SHIP, "tree-1;")));
      when(drafts.drafted(task)).thenReturn(true);
      when(drafts.unspentDigest(task)).thenReturn(Optional.of("d2"));
      when(changes.state(task)).thenReturn(Optional.of("tree-1;"));
      when(stops.mayShip("ABC-42")).thenReturn(true);

      assertThat(
              new ShipDue(drafts, stops, new ShipContent(changes, drafts), findings, authors)
                  .notDueBecause("ABC-42", task))
          .isEmpty();
    }
  }

  @Nested
  class NotDueRules {
    @Test
    void isNotDueForHandBackWhoseBranchIsPushedUnchangedAndDraftsNothing() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
      when(stops.mayShip("ABC-42")).thenReturn(true);

      assertThat(
              new ShipDue(drafts, stops, new ShipContent(changes, drafts), findings, authors)
                  .notDueBecause("ABC-42", task))
          .contains(ShipResult.HOLDS_EVERYTHING);
    }

    @Test
    void isNotDueWhileDraftsWaitThatNoShipWillPost() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
      when(changes.anythingNewToShip(task)).thenReturn(true);
      when(drafts.drafted(task)).thenReturn(true);
      when(drafts.heldForHuman(task)).thenReturn(true);
      when(stops.mayShip("ABC-42")).thenReturn(true);

      assertThat(
              new ShipDue(drafts, stops, new ShipContent(changes, drafts), findings, authors)
                  .notDueBecause("ABC-42", task))
          .contains(ShipResult.DRAFTS_HELD);
    }

    @Test
    void isNotDueWhileTheReviewBeforeTheShipHasNotReadTheChange() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
      when(changes.anythingNewToShip(task)).thenReturn(true);
      when(findings.awaiting("ABC-42")).thenReturn(Optional.of("the review has not read it yet"));
      when(stops.mayShip("ABC-42")).thenReturn(true);

      assertThat(
              new ShipDue(drafts, stops, new ShipContent(changes, drafts), findings, authors)
                  .notDueBecause("ABC-42", task))
          .contains(ShipResult.FINDINGS_AWAITING);
    }

    @Test
    void awaitsTheReviewBeforeTheShipWhereNothingIsNewToShip() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
      when(findings.awaiting("ABC-42")).thenReturn(Optional.of("the review has not read it yet"));
      when(stops.mayShip("ABC-42")).thenReturn(true);

      assertThat(
              new ShipDue(drafts, stops, new ShipContent(changes, drafts), findings, authors)
                  .notDueBecause("ABC-42", task))
          .contains(ShipResult.FINDINGS_AWAITING);
    }

    @Test
    void isNotDueWhereTheLoopStopForbidsAnotherShip() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
      when(changes.anythingNewToShip(task)).thenReturn(true);

      assertThat(
              new ShipDue(drafts, stops, new ShipContent(changes, drafts), findings, authors)
                  .notDueBecause("ABC-42", task))
          .contains(ShipResult.LOOP_STOPPED);
    }

    @Test
    void shipPressedOnThisVeryTreeIsNotDueAgain() {
      TaskState task =
          TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
              .build()
              .withWork(
                  work -> work.withTurn(Turn.none().withMark(TurnMarks.PRESSED_SHIP, "tree-1;")));
      when(changes.anythingNewToShip(task)).thenReturn(true);
      when(changes.state(task)).thenReturn(Optional.of("tree-1;"));
      when(stops.mayShip("ABC-42")).thenReturn(true);

      assertThat(
              new ShipDue(drafts, stops, new ShipContent(changes, drafts), findings, authors)
                  .notDueBecause("ABC-42", task))
          .contains(ShipResult.HOLDS_EVERYTHING);
    }

    @Test
    void theSameTreeAndTheSameDraftsAreNotDueAgain() {
      TaskState task =
          TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
              .build()
              .withWork(w ->
                  w.withTurn(Turn.none().withMark(TurnMarks.PRESSED_SHIP, "tree-1;|drafts:d1")));
      when(drafts.drafted(task)).thenReturn(true);
      when(drafts.unspentDigest(task)).thenReturn(Optional.of("d1"));
      when(changes.state(task)).thenReturn(Optional.of("tree-1;"));
      when(stops.mayShip("ABC-42")).thenReturn(true);

      assertThat(
              new ShipDue(drafts, stops, new ShipContent(changes, drafts), findings, authors)
                  .notDueBecause("ABC-42", task))
          .contains(ShipResult.HOLDS_EVERYTHING);
    }

    @Test
    void readsAgainTheAuthorsOfUnknownKindBeforeAskingWhetherDraftsHoldTheShip() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();

      new ShipDue(drafts, stops, new ShipContent(changes, drafts), findings, authors)
          .notDueBecause("ABC-42", task);

      InOrder order = inOrder(authors, drafts);
      order.verify(authors).relabel("ABC-42", task);
      order.verify(drafts).heldForHuman(task);
    }
  }
}
