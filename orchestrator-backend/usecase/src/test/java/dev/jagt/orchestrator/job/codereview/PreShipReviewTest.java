package dev.jagt.orchestrator.job.codereview;

import static dev.jagt.orchestrator.job.codereview.TestPreShipTreeBuilder.preShipTree;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.codereview.request.LedgerEntry;
import dev.jagt.orchestrator.job.codereview.request.RequestLedger;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.service.CodeReviewSettings.Settings;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.service.round.RoundRelay;
import dev.jagt.orchestrator.service.round.RoundSource;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

class PreShipReviewTest {
  private final StateService state = mock(StateService.class);
  private final WorktreeDiffs changes = mock(WorktreeDiffs.class);
  private final PreShipPanel panel = mock(PreShipPanel.class);
  private final PreShipCoverage coverage = mock(PreShipCoverage.class);
  private final RoundRelay relay = mock(RoundRelay.class);
  private final PreShipReview review = new PreShipReview(state, changes, panel, coverage, relay);

  private final TaskState handedBack =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build();
  private final Finding leak = new Finding("A.java", "leaks", "", "wrong", "close()", "resource");
  private final Finding taste = new Finding("A.java", "naming", "", "noise", "x", "taste");

  @BeforeEach
  void nothingIsHeldYetAndTheSessionHandedBack() {
    when(panel.held("ABC-42")).thenReturn(RequestLedger.of("tree:ABC-42", "proj", "ABC-42"));
    when(state.tasks()).thenReturn(Map.of("ABC-42", handedBack));
    when(changes.reviewKey(handedBack)).thenReturn("t1");
    when(changes.diffRead(handedBack)).thenReturn(preShipTree().diffRead());
    when(panel.review(any(), any(), any(), any(), any(), any()))
        .thenReturn(preShipTree().judgement());
  }

  @Test
  void relaysEachFindingToTheSessionAsReviewRoundWhenItHandsBack() {
    when(panel.review(any(), any(), any(), any(), any(), any()))
        .thenReturn(preShipTree().judgedReady(leak, taste).judgement());
    when(relay.relay(any(), any(), any(), any(), any(), any()))
        .thenReturn(new SweepResult(SweepResult.Kind.RELAYED, "relayed"));

    review.run("", Settings.defaults());

    ArgumentCaptor<ReviewFacts> round = ArgumentCaptor.captor();
    verify(relay)
        .relay(
            eq("ABC-42"),
            eq(RoundSource.TREE),
            any(),
            round.capture(),
            eq(RoundIds.forTree("t1")),
            eq("none"));
    assertThat(round.getValue().discussion().threads())
        .containsExactly("reviewer: `A.java`: leaks");
    verify(coverage).raise("ABC-42", List.of(leak));
    verify(panel)
        .record(
            "ABC-42",
            handedBack,
            List.of(new LedgerEntry.Read("t1", LedgerEntry.Read.Coverage.REVIEWED)));
  }

  @Test
  void relaysNothingAndMarksTheTreeReadWhenTheDiffIsClean() {
    review.run("", Settings.defaults());

    Mockito.verifyNoInteractions(relay);
    verify(panel)
        .record(
            "ABC-42",
            handedBack,
            List.of(new LedgerEntry.Read("t1", LedgerEntry.Read.Coverage.REVIEWED)));
  }

  @Test
  void readsTheTreeAgainWhenTheRoundWasNotRelayed() {
    when(panel.review(any(), any(), any(), any(), any(), any()))
        .thenReturn(preShipTree().judgedReady(leak).judgement());
    when(relay.relay(any(), any(), any(), any(), any(), any()))
        .thenReturn(new SweepResult(SweepResult.Kind.STOPPED, "stopped"));

    review.run("", Settings.defaults());

    verify(panel).record("ABC-42", handedBack, List.of());
    verify(coverage, Mockito.never()).raise(any(), any());
  }

  @Nested
  class Skips {

    @Test
    void asksNoModelForTreeAlreadyRead() {
      when(panel.held("ABC-42"))
          .thenReturn(
              new RequestLedger(
                  "tree:ABC-42",
                  "proj",
                  "ABC-42",
                  List.of(new LedgerEntry.Read("t1", LedgerEntry.Read.Coverage.REVIEWED))));

      review.run("", Settings.defaults());

      verify(panel, Mockito.never()).review(any(), any(), any(), any(), any(), any());
      Mockito.verifyNoInteractions(relay);
    }

    @Test
    void asksNoModelAgainForTreeWhoseReadFailed() {
      when(panel.held("ABC-42"))
          .thenReturn(
              new RequestLedger(
                  "tree:ABC-42",
                  "proj",
                  "ABC-42",
                  List.of(new LedgerEntry.Failed("t1", "no model"))));

      review.run("", Settings.defaults());

      verify(panel, Mockito.never()).review(any(), any(), any(), any(), any(), any());
      Mockito.verifyNoInteractions(relay);
    }

    @Test
    void readsTheTreeOfTaskThatHoldsRequestBeforeItsNextPush() {
      TaskState shipped =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
              .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("https://host/mr/9")))
              .build();
      when(state.tasks()).thenReturn(Map.of("ABC-42", shipped));
      when(changes.reviewKey(shipped)).thenReturn("t9");
      when(changes.diffRead(shipped)).thenReturn(preShipTree().diffRead());

      review.run("", Settings.defaults());

      verify(panel).review(any(), any(), any(), any(), any(), any());
    }

    @Test
    void asksNoModelWhileTheSessionStillWorks() {
      TaskState working = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();
      when(state.tasks()).thenReturn(Map.of("ABC-42", working));

      review.run("", Settings.defaults());

      Mockito.verifyNoInteractions(panel, relay);
    }
  }

  @Nested
  class DiffReads {

    @Test
    void marksTheTreeReadWhenItsDiffIsEmpty() {
      when(changes.diffRead(handedBack)).thenReturn(preShipTree().withDiff("").diffRead());

      review.run("", Settings.defaults());

      verify(panel, Mockito.never()).review(any(), any(), any(), any(), any(), any());
      Mockito.verifyNoInteractions(relay);
      verify(panel)
          .record(
              "ABC-42",
              handedBack,
              List.of(new LedgerEntry.Read("t1", LedgerEntry.Read.Coverage.SKIPPED)));
    }

    @Test
    void recordsTheFailureSoNoShipWaitsOnItAndTheTreeIsReadAgainOnlyWhenItChanges() {
      when(panel.review(any(), any(), any(), any(), any(), any()))
          .thenReturn(preShipTree().judgedFailed("no model").judgement());

      review.run("", Settings.defaults());

      Mockito.verifyNoInteractions(relay);
      verify(panel).record("ABC-42", handedBack, List.of(new LedgerEntry.Failed("t1", "no model")));
    }

    @Test
    void launchesNoReviewerWhenTheDiffCouldNotBeRead() {
      when(changes.diffRead(handedBack)).thenReturn(preShipTree().withUnreadableDiff().diffRead());

      review.run("", Settings.defaults());

      verify(panel, Mockito.never()).review(any(), any(), any(), any(), any(), any());
      verify(panel, Mockito.never()).record(any(), any(), any());
      Mockito.verifyNoInteractions(relay);
    }
  }
}
