package dev.jagt.orchestrator.job.codereview;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.codereview.request.ReviewLedger;
import dev.jagt.orchestrator.job.codereview.request.Subject;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.service.CodeReviewSettings.Settings;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.service.assistant.RoundReader;
import dev.jagt.orchestrator.service.master.ChargedReviews;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CodeReviewPanelFailuresTest {

  @TempDir private Path root;

  private final ChargedReviews charged = mock(ChargedReviews.class);
  private final Assistants assistants = mock(Assistants.class);
  private final OrchestratorPaths paths = mock(OrchestratorPaths.class);
  private final ReviewLedger ledger = mock(ReviewLedger.class);

  @Test
  void changeReadThatFailedFaultsItsJobWithTheHostsCause() {
    JobOutcome outcome = ReviewReads.unread(Answer.failed(TokenUsage.NONE, "the host refused"));

    assertThat(outcome).isEqualTo(JobOutcome.faulted("the host refused"));
  }

  @Test
  void changeReadThatFailedWithoutCauseFaultsItsJobAsUnread() {
    JobOutcome outcome = ReviewReads.unread(Answer.failed(TokenUsage.NONE, ""));

    assertThat(outcome).isEqualTo(JobOutcome.faulted("the request was unread"));
  }

  @Test
  void anUnreadableBriefFailsTheJudgementWithItsCause() {
    when(paths.root()).thenReturn(root);
    Subject other = new Subject("shop", "https://h/a/b/7", "git@h:a/b.git", "");

    Judgement judged =
        new CodeReviewPanel(
                charged,
                paths,
                new ReviewReads(new RoundReader(assistants)),
                new PreShipCoverage(stateService().withRoot(root).build()),
                ledger)
            .review(other, RequestChange.defaults(), root, "", Settings.defaults());

    assertThat(ReviewReads.outcomeOf(judged))
        .isEqualTo(JobOutcome.faulted("the code reviewer's brief is unreadable"));
  }
}
