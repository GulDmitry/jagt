package dev.jagt.orchestrator.job.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.master.ShipResult;
import dev.jagt.orchestrator.service.review.ReviewDrafts;
import dev.jagt.orchestrator.service.review.UnknownAuthors;
import dev.jagt.orchestrator.service.round.UnansweredFindings;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class ShipDueTest {

  private final ReviewDrafts drafts = mock(ReviewDrafts.class);
  private final TaskStops stops = mock(TaskStops.class);
  private final UnansweredFindings findings = mock(UnansweredFindings.class);
  private final UnknownAuthors authors = mock(UnknownAuthors.class);
  private final ShipContent content = mock(ShipContent.class);

  @Nested
  class HandBackDue {
    @Test
    void isDueForHandBackCarryingNewWork() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
      when(content.anythingNew(task)).thenReturn(true);
      when(stops.mayShip("ABC-42")).thenReturn(true);

      assertThat(
              new ShipDue(drafts, stops, content, findings, authors).notDueBecause("ABC-42", task))
          .isEmpty();
    }

    @Test
    void isDueForHandBackWhoseBranchIsUnchangedButDraftsReplies() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
      when(drafts.drafted(task)).thenReturn(true);
      when(stops.mayShip("ABC-42")).thenReturn(true);

      assertThat(
              new ShipDue(drafts, stops, content, findings, authors).notDueBecause("ABC-42", task))
          .isEmpty();
    }
  }

  @Nested
  class NotDueRules {
    @Test
    void isNotDueForHandBackWhoseBranchIsPushedUnchangedAndDraftsNothing() {
      TaskState task =
          TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
              .repos(
                  List.of(
                      TaskRepo.of("demo", "/wt")
                          .withMrUrl("https://gitlab.example.invalid/g/p/-/merge_requests/3")))
              .build();
      when(stops.mayShip("ABC-42")).thenReturn(true);

      assertThat(
              new ShipDue(drafts, stops, content, findings, authors).notDueBecause("ABC-42", task))
          .contains(ShipResult.HOLDS_EVERYTHING);
    }

    @Test
    void namesNoRequestWhereNoneIsRecordedThoughTheBranchIsShippedAsItStands() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
      when(content.shippedAsItStands(task)).thenReturn(true);
      when(stops.mayShip("ABC-42")).thenReturn(true);

      assertThat(
              new ShipDue(drafts, stops, content, findings, authors).notDueBecause("ABC-42", task))
          .contains(ShipResult.NOTHING_NEW);
    }

    @Test
    void isNotDueWhileDraftsWaitThatNoShipWillPost() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
      when(content.anythingNew(task)).thenReturn(true);
      when(drafts.drafted(task)).thenReturn(true);
      when(drafts.heldForHuman(task)).thenReturn(true);
      when(stops.mayShip("ABC-42")).thenReturn(true);

      assertThat(
              new ShipDue(drafts, stops, content, findings, authors).notDueBecause("ABC-42", task))
          .contains(ShipResult.DRAFTS_HELD);
    }

    @Test
    void isNotDueWhileTheReviewBeforeTheShipHasNotReadTheChange() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
      when(content.anythingNew(task)).thenReturn(true);
      when(findings.awaiting("ABC-42")).thenReturn(Optional.of("the review has not read it yet"));
      when(stops.mayShip("ABC-42")).thenReturn(true);

      assertThat(
              new ShipDue(drafts, stops, content, findings, authors).notDueBecause("ABC-42", task))
          .contains(ShipResult.FINDINGS_AWAITING);
    }

    @Test
    void awaitsTheReviewBeforeTheShipWhereNothingIsNewToShip() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
      when(findings.awaiting("ABC-42")).thenReturn(Optional.of("the review has not read it yet"));
      when(stops.mayShip("ABC-42")).thenReturn(true);

      assertThat(
              new ShipDue(drafts, stops, content, findings, authors).notDueBecause("ABC-42", task))
          .contains(ShipResult.FINDINGS_AWAITING);
    }

    @Test
    void isNotDueWhereTheLoopStopForbidsAnotherShip() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
      when(content.anythingNew(task)).thenReturn(true);

      assertThat(
              new ShipDue(drafts, stops, content, findings, authors).notDueBecause("ABC-42", task))
          .contains(ShipResult.LOOP_STOPPED);
    }

    @Test
    void shipPressedOnThisVeryContentIsNotDueAgain() {
      TaskState task =
          TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
              .repos(
                  List.of(
                      TaskRepo.of("demo", "/wt")
                          .withMrUrl("https://gitlab.example.invalid/g/p/-/merge_requests/3")))
              .build();
      when(content.anythingNew(task)).thenReturn(true);
      when(content.shippedAsItStands(task)).thenReturn(true);
      when(stops.mayShip("ABC-42")).thenReturn(true);

      assertThat(
              new ShipDue(drafts, stops, content, findings, authors).notDueBecause("ABC-42", task))
          .contains(ShipResult.HOLDS_EVERYTHING);
    }

    @Test
    void readsAgainTheAuthorsOfUnknownKindBeforeAskingWhetherDraftsHoldTheShip() {
      TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();

      new ShipDue(drafts, stops, content, findings, authors).notDueBecause("ABC-42", task);

      InOrder order = inOrder(authors, drafts);
      order.verify(authors).relabel("ABC-42", task);
      order.verify(drafts).heldForHuman(task);
    }
  }
}
