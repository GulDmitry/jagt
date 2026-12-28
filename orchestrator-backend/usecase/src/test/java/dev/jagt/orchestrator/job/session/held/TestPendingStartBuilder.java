package dev.jagt.orchestrator.job.session.held;

import dev.jagt.orchestrator.task.launch.LaunchRequest;
import dev.jagt.orchestrator.task.launch.PendingStart;
import dev.jagt.orchestrator.task.launch.PendingStart.Placement;
import lombok.With;

@With
public record TestPendingStartBuilder(String key, long startedAt) {

  public static TestPendingStartBuilder pendingStart() {
    return new TestPendingStartBuilder("ABC-42", 0L);
  }

  public PendingStart build() {
    return new PendingStart(key, LaunchRequest.of(key), startedAt, Placement.PLACED, "waits", null);
  }
}
