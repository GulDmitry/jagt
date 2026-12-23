package dev.jagt.orchestrator.job.codereview;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.codereview.request.ReviewLedger;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.service.CodeReviewSettings.Settings;
import dev.jagt.orchestrator.service.plan.PlanBaseline;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class PreShipPanelTest {

  @Test
  void givesTheReviewerTheApprovedPlanAsTheDescription() {
    CodeReviewPanel panel = mock(CodeReviewPanel.class);
    PlanBaseline plan = mock(PlanBaseline.class);
    when(plan.approved("ABC-42")).thenReturn("## Acceptance criteria\n- log the payload [here]\n");
    TaskState handedBack = TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build();

    new PreShipPanel(panel, plan, mock(ReviewLedger.class))
        .review("ABC-42", handedBack, "t1", "+log\n", "", Settings.defaults());

    ArgumentCaptor<RequestChange> change = ArgumentCaptor.captor();
    verify(panel).review(any(), change.capture(), any(), anyString(), any());
    assertThat(change.getValue().description())
        .isEqualTo("## Acceptance criteria\n- log the payload [here]\n");
  }
}
