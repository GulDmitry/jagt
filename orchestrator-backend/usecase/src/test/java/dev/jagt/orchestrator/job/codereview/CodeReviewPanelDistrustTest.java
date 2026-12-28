package dev.jagt.orchestrator.job.codereview;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.job.codereview.request.ReviewLedger;
import dev.jagt.orchestrator.service.master.ChargedReviews;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CodeReviewPanelDistrustTest {

  private final ChargedReviews charged = mock(ChargedReviews.class);

  @Test
  void passesOnWhyTheTasksGitIsNotTrusted() {
    when(charged.distrust("ABC-42")).thenReturn(Optional.of("user.email added"));
    CodeReviewPanel panel =
        new CodeReviewPanel(
            charged,
            mock(OrchestratorPaths.class),
            mock(ReviewReads.class),
            mock(PreShipCoverage.class),
            mock(ReviewLedger.class));

    assertThat(panel.distrust("ABC-42")).contains("user.email added");
    assertThat(panel.distrust("ABC-43")).isEmpty();
  }
}
