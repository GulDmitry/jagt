package dev.jagt.orchestrator.job.session.held;

import static dev.jagt.orchestrator.job.session.held.TestPendingStartBuilder.pendingStart;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.service.TaskLauncher;
import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.service.launch.pending.PendingStarts;
import dev.jagt.orchestrator.task.launch.PendingStart;

record HeldStartsWorldModel(
    PendingStarts starts,
    StartGate gate,
    TaskLauncher launcher,
    HeldStarts held,
    PendingStart oldest,
    PendingStart newest) {

  static HeldStartsWorldModel of() {
    PendingStarts starts = mock(PendingStarts.class);
    StartGate gate = mock(StartGate.class);
    TaskLauncher launcher = mock(TaskLauncher.class);
    return new HeldStartsWorldModel(
        starts,
        gate,
        launcher,
        new HeldStarts(starts, gate, new HeldStartResume(launcher, starts)),
        pendingStart().build(),
        pendingStart().withKey("ABC-43").withStartedAt(1L).build());
  }
}
