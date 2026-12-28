package dev.jagt.orchestrator.job.codereview;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.job.codereview.request.LedgerEntry;
import dev.jagt.orchestrator.job.codereview.request.RequestLedger;
import dev.jagt.orchestrator.job.codereview.request.ReviewLedger;
import dev.jagt.orchestrator.job.codereview.request.Subject;
import dev.jagt.orchestrator.service.plan.PlanBaseline;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class PreShipPanelRecordTest {

  @Test
  void entriesOfTaskReachTheLedgerOfItsOwnChange() {
    CodeReviewPanel panel = mock(CodeReviewPanel.class);
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build();
    List<LedgerEntry> entries = List.of(new LedgerEntry.Posted("T1", "k1"));

    new PreShipPanel(panel, mock(PlanBaseline.class), mock(ReviewLedger.class))
        .record("ABC-42", task, entries);

    ArgumentCaptor<Subject> holder = ArgumentCaptor.captor();
    verify(panel).record(holder.capture(), anyList());
    assertThat(holder.getValue().url()).isEqualTo(RequestLedger.treeKey("ABC-42"));
    assertThat(holder.getValue().taskId()).isEqualTo("ABC-42");
    verify(panel).record(holder.getValue(), entries);
  }
}
