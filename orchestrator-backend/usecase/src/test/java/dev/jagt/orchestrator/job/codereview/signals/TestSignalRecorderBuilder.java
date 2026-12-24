package dev.jagt.orchestrator.job.codereview.signals;

import dev.jagt.orchestrator.job.codereview.CodeReviewPanel;

public record TestSignalRecorderBuilder() {

  public static TestSignalRecorderBuilder signalRecorder() {
    return new TestSignalRecorderBuilder();
  }

  public SignalRecorder build(
      ReviewStats stats, CodeReviewPanel panel, ReviewResolutions resolutions) {
    return new SignalRecorder(stats, panel, resolutions);
  }
}
