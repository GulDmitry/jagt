package dev.jagt.orchestrator.job.triage;

import dev.jagt.orchestrator.task.stop.StopTriage;

public record TestStopTriageBuilder() {

  public static TestStopTriageBuilder stopTriage() {
    return new TestStopTriageBuilder();
  }

  public StopTriage build() {
    return new StopTriage(
        StopTriage.Who.JAGT,
        "ships counted past a merge",
        "H",
        StopTriage.Lift.SAFE,
        "request merged",
        "");
  }
}
