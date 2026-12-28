package dev.jagt.orchestrator.job.codereview;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.codereview.request.ReviewLedger;
import dev.jagt.orchestrator.service.plan.PlanBaseline;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PreShipPanelDistrustTest {

  @Test
  void passesOnWhyTheTasksGitIsNotTrusted() {
    CodeReviewPanel panel = mock(CodeReviewPanel.class);
    when(panel.distrust("ABC-42")).thenReturn(Optional.of("user.email added"));
    PreShipPanel preShip =
        new PreShipPanel(panel, mock(PlanBaseline.class), mock(ReviewLedger.class));

    assertThat(preShip.distrust("ABC-42")).contains("user.email added");
    assertThat(preShip.distrust("ABC-43")).isEmpty();
  }
}
