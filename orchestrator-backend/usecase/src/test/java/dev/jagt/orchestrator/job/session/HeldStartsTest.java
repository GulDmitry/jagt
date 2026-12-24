package dev.jagt.orchestrator.job.session;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.TaskLauncher;
import dev.jagt.orchestrator.service.launch.PendingStarts;
import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.task.launch.LaunchRequest;
import dev.jagt.orchestrator.task.launch.PendingStart;
import dev.jagt.orchestrator.task.launch.PendingStart.Placement;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("scenario:server-environment/a-start-waits-for-memory")
class HeldStartsTest {

  private final PendingStarts starts = mock(PendingStarts.class);
  private final StartGate gate = mock(StartGate.class);
  private final TaskLauncher launcher = mock(TaskLauncher.class);
  private final HeldStarts held = new HeldStarts(starts, gate, launcher);
  private final PendingStart oldest =
      new PendingStart("ABC-42", LaunchRequest.of("ABC-42"), 0L, Placement.PLACED, "waits");
  private final PendingStart newest =
      new PendingStart("ABC-43", LaunchRequest.of("ABC-43"), 1L, Placement.PLACED, "waits");

  @Test
  void runsTheOldestWaitingStartOnceTheMemoryHasRoom() {
    when(starts.waiting()).thenReturn(List.of(oldest, newest));
    when(gate.shortage()).thenReturn(Optional.empty());

    held.runWhenRoom();

    verify(launcher).resumeStart("ABC-42");
  }

  @Test
  void startsNothingWhileTheMemoryStillHasNoRoom() {
    when(starts.waiting()).thenReturn(List.of(oldest));
    when(gate.shortage()).thenReturn(Optional.of("waits for memory"));

    held.runWhenRoom();

    verifyNoInteractions(launcher);
  }

  @Test
  void startsNothingWhereNoStartWaits() {
    when(starts.waiting()).thenReturn(List.of());
    when(gate.shortage()).thenReturn(Optional.empty());

    held.runWhenRoom();

    verifyNoInteractions(launcher);
  }
}
