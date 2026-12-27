package dev.jagt.orchestrator.job.codereview;

import static dev.jagt.orchestrator.job.codereview.TestPreShipTreeBuilder.preShipTree;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry;
import dev.jagt.orchestrator.job.codereview.request.RequestLedger;
import dev.jagt.orchestrator.service.CodeReviewSettings.Settings;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.round.RoundRelay;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PreShipReviewOutcomeTest {
  private final StateService state = mock(StateService.class);
  private final WorktreeDiffs changes = mock(WorktreeDiffs.class);
  private final PreShipPanel panel = mock(PreShipPanel.class);
  private final PreShipReview review =
      new PreShipReview(state, changes, panel, mock(PreShipCoverage.class), mock(RoundRelay.class));
  private final TaskState handedBack =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build();

  @BeforeEach
  void aTaskHandedBackWithNothingHeld() {
    when(state.tasks()).thenReturn(Map.of("ABC-42", handedBack));
    when(panel.held("ABC-42")).thenReturn(RequestLedger.of("tree:ABC-42", "proj", "ABC-42"));
    when(changes.reviewKey(handedBack)).thenReturn("t1");
    when(changes.diffRead(handedBack)).thenReturn(preShipTree().diffRead());
  }

  @Test
  @Tag("scenario:code-review/c2-the-read-fails-the-reviewer-is-off-or-the-diff-is-empty")
  void ranAndLedgersTheFailureOfTheReviewThatFailed() {
    when(panel.review(any(), any(), any(), any(), any(), any()))
        .thenReturn(preShipTree().judgedFailed("the review stopped").judgement());

    JobOutcome outcome = review.run("", Settings.defaults());

    assertThat(outcome).isEqualTo(JobOutcome.ran());
    verify(panel)
        .record("ABC-42", handedBack, List.of(new LedgerEntry.Failed("t1", "the review stopped")));
  }

  @Test
  @Tag("scenario:git-trust/a-task-parked-on-its-git-state-is-not-read")
  void ranAndReadsNothingWhileTheTasksGitIsNotTrusted() {
    when(panel.distrust("ABC-42"))
        .thenReturn(Optional.of("git config or hooks changed since trusted: user.email added"));
    when(panel.review(any(), any(), any(), any(), any(), any()))
        .thenReturn(preShipTree().judgedFailed("git config or hooks changed").judgement());

    JobOutcome outcome = review.run("", Settings.defaults());

    assertThat(outcome).isEqualTo(JobOutcome.ran());
    verify(panel, never()).review(any(), any(), any(), any(), any(), any());
    verify(panel, never()).record(any(), any(), any());
  }

  @Test
  void ranWhenTheReviewFoundNothingToFault() {
    when(panel.review(any(), any(), any(), any(), any(), any()))
        .thenReturn(preShipTree().judgement());

    JobOutcome outcome = review.run("", Settings.defaults());

    assertThat(outcome).isEqualTo(JobOutcome.ran());
  }
}
