package dev.jagt.orchestrator.job.codereview.signals;

import dev.jagt.orchestrator.job.codereview.request.ReviewLedger;
import dev.jagt.orchestrator.job.codereview.request.ReviewSubjects;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;

public record TestReviewSignalsJobBuilder() {

  public static TestReviewSignalsJobBuilder reviewSignalsJob() {
    return new TestReviewSignalsJobBuilder();
  }

  public ReviewSignalsJob build(
      ReviewLedger ledger, ReviewSubjects subjects, RequestNotes notes, SignalRecorder recorder) {
    return new ReviewSignalsJob(ledger, subjects, notes, recorder);
  }
}
