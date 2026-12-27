package dev.jagt.orchestrator.job.codereview.signals;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.job.codereview.CodeReviewPanel;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry;
import dev.jagt.orchestrator.job.codereview.request.RequestLedger;
import java.util.List;
import org.junit.jupiter.api.Test;

class SignalRecorderLedgerTest {

  private final CodeReviewPanel panel = mock(CodeReviewPanel.class);
  private final SignalRecorder recorder =
      new SignalRecorder(mock(ReviewStats.class), panel, mock(ReviewResolutions.class));
  private final RequestLedger row = RequestLedger.of("https://h/a/b/pull/7", "shop", "t1");

  @Test
  void aMergedRequestEndsItsLedgerWithTheCause() {
    recorder.ended(row, "merged");

    verify(panel).record(row.holder(), List.of(new LedgerEntry.Ended("merged")));
  }

  @Test
  void aRequestMetForTheFirstTimeGetsItsLedger() {
    recorder.opened(row);

    verify(panel).open(row.holder());
  }
}
