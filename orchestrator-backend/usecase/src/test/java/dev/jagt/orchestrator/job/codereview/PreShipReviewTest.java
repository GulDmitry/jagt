package dev.jagt.orchestrator.job.codereview;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.codereview.request.LedgerEntry;
import dev.jagt.orchestrator.job.codereview.request.RequestLedger;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.service.RoundRelay;
import dev.jagt.orchestrator.service.RoundSource;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs.DiffRead;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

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
  void nothingIsHeldYet() {
    when(panel.held("ABC-42")).thenReturn(RequestLedger.of("tree:ABC-42", "proj", "ABC-42"));
  }

  @Test
  void relaysEachFindingToTheSessionAsReviewRoundWhenItHandsBack() {
    when(state.tasks()).thenReturn(Map.of("ABC-42", handedBack));
    when(changes.reviewKey(handedBack)).thenReturn("t1");
    when(changes.diffRead(handedBack)).thenReturn(new DiffRead("+line1\n", ""));
    when(panel.review(any(), any(), any(), any(), anyString()))
        .thenReturn(
            new Judgement("", Verdict.READY, List.of(leak, taste), "", List.of(), "", Press.NONE));
    when(relay.relay(any(), any(), any(), any(), any(), any()))
        .thenReturn(new SweepResult(SweepResult.Kind.RELAYED, "relayed"));

    review.run("");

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
    when(state.tasks()).thenReturn(Map.of("ABC-42", handedBack));
    when(changes.reviewKey(handedBack)).thenReturn("t2");
    when(changes.diffRead(handedBack)).thenReturn(new DiffRead("+line2\n", ""));
    when(panel.review(any(), any(), any(), any(), anyString()))
        .thenReturn(new Judgement("", Verdict.READY, List.of(), "", List.of(), "", Press.NONE));

    review.run("");

    verifyNoInteractions(relay);
    verify(panel)
        .record(
            "ABC-42",
            handedBack,
            List.of(new LedgerEntry.Read("t2", LedgerEntry.Read.Coverage.REVIEWED)));
  }

  @Test
  void asksNoModelForTreeAlreadyRead() {
    when(panel.held("ABC-42"))
        .thenReturn(
            new RequestLedger(
                "tree:ABC-42",
                "proj",
                "ABC-42",
                List.of(new LedgerEntry.Read("t3", LedgerEntry.Read.Coverage.REVIEWED))));
    when(state.tasks()).thenReturn(Map.of("ABC-42", handedBack));
    when(changes.reviewKey(handedBack)).thenReturn("t3");

    review.run("");

    verify(panel, never()).review(any(), any(), any(), any(), anyString());
    verifyNoInteractions(relay);
  }

  @Test
  void asksNoModelAgainForTreeWhoseReadFailed() {
    when(panel.held("ABC-42"))
        .thenReturn(
            new RequestLedger(
                "tree:ABC-42",
                "proj",
                "ABC-42",
                List.of(new LedgerEntry.Failed("t4", "no model"))));
    when(state.tasks()).thenReturn(Map.of("ABC-42", handedBack));
    when(changes.reviewKey(handedBack)).thenReturn("t4");

    review.run("");

    verify(panel, never()).review(any(), any(), any(), any(), anyString());
    verifyNoInteractions(relay);
  }

  @Test
  void readsTheTreeOfTaskThatHoldsRequestBeforeItsNextPush() {
    TaskState shipped =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("https://host/mr/9")))
            .build();
    when(state.tasks()).thenReturn(Map.of("ABC-42", shipped));
    when(changes.reviewKey(shipped)).thenReturn("t9");
    when(changes.diffRead(shipped)).thenReturn(new DiffRead("+line9\n", ""));
    when(panel.review(any(), any(), any(), any(), anyString()))
        .thenReturn(new Judgement("", Verdict.READY, List.of(), "", List.of(), "", Press.NONE));

    review.run("");

    verify(panel).review(any(), any(), any(), any(), anyString());
  }

  @Test
  void asksNoModelWhileTheSessionStillWorks() {
    TaskState working = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();
    when(state.tasks()).thenReturn(Map.of("ABC-42", working));

    review.run("");

    verifyNoInteractions(panel, relay);
  }

  @Test
  void marksTheTreeReadWhenItsDiffIsEmpty() {
    when(state.tasks()).thenReturn(Map.of("ABC-42", handedBack));
    when(changes.reviewKey(handedBack)).thenReturn("t8");
    when(changes.diffRead(handedBack)).thenReturn(new DiffRead("", ""));

    review.run("");

    verify(panel, never()).review(any(), any(), any(), any(), anyString());
    verifyNoInteractions(relay);
    verify(panel)
        .record(
            "ABC-42",
            handedBack,
            List.of(new LedgerEntry.Read("t8", LedgerEntry.Read.Coverage.SKIPPED)));
  }

  @Test
  void recordsTheFailureSoNoShipWaitsOnItAndTheTreeIsReadAgainOnlyWhenItChanges() {
    when(state.tasks()).thenReturn(Map.of("ABC-42", handedBack));
    when(changes.reviewKey(handedBack)).thenReturn("t6");
    when(changes.diffRead(handedBack)).thenReturn(new DiffRead("+line6\n", ""));
    when(panel.review(any(), any(), any(), any(), anyString()))
        .thenReturn(Judgement.failed("no model"));

    review.run("");

    verifyNoInteractions(relay);
    verify(panel).record("ABC-42", handedBack, List.of(new LedgerEntry.Failed("t6", "no model")));
  }

  @Test
  void launchesNoReviewerWhenTheDiffCouldNotBeRead() {
    when(state.tasks()).thenReturn(Map.of("ABC-42", handedBack));
    when(changes.reviewKey(handedBack)).thenReturn("t5");
    when(changes.diffRead(handedBack))
        .thenReturn(new DiffRead("# proj\njagt could not read it: no remote\n", "no remote"));

    review.run("");

    verify(panel, never()).review(any(), any(), any(), any(), anyString());
    verify(panel, never()).record(any(), any(), any());
    verifyNoInteractions(relay);
  }

  @Test
  void readsTheTreeAgainWhenTheRoundWasNotRelayed() {
    when(state.tasks()).thenReturn(Map.of("ABC-42", handedBack));
    when(changes.reviewKey(handedBack)).thenReturn("t7");
    when(changes.diffRead(handedBack)).thenReturn(new DiffRead("+line7\n", ""));
    when(panel.review(any(), any(), any(), any(), anyString()))
        .thenReturn(new Judgement("", Verdict.READY, List.of(leak), "", List.of(), "", Press.NONE));
    when(relay.relay(any(), any(), any(), any(), any(), any()))
        .thenReturn(new SweepResult(SweepResult.Kind.STOPPED, "stopped"));

    review.run("");

    verify(panel).record("ABC-42", handedBack, List.of());
    verify(coverage, never()).raise(any(), any());
  }
}
