package dev.jagt.orchestrator.job.review;

import lombok.Getter;

@Getter
final class FakeJobTimeline {

  private FakeJobJobs jobs;
  private int version;
  private int starts;
  private int edits;
  private boolean restartAsked;

  FakeJobTimeline(FakeJobJobs jobs) {
    this.jobs = jobs;
  }

  void restarted(FakeJobJobs next) {
    starts++;
    restartAsked = false;
    jobs = next;
  }

  void changed(Runnable change) {
    change.run();
    version++;
  }

  void edited() {
    edits++;
  }

  boolean firstRestartAsk() {
    if (restartAsked) {
      return false;
    }
    restartAsked = true;
    return true;
  }
}
