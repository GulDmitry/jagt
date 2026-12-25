package dev.jagt.orchestrator.job.session.held;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.TaskLauncher;
import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.service.launch.pending.PendingStarts;
import dev.jagt.orchestrator.task.launch.LaunchRequest;
import dev.jagt.orchestrator.task.launch.Launched;
import dev.jagt.orchestrator.task.launch.PendingStart;
import dev.jagt.orchestrator.task.launch.PendingStart.Placement;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("scenario:server-environment/a-start-waits-for-memory")
class HeldStartsTest {

  private final PendingStarts starts = mock(PendingStarts.class);
  private final StartGate gate = mock(StartGate.class);
  private final TaskLauncher launcher = mock(TaskLauncher.class);
  private final FakeJobFaults faults = new FakeJobFaults();
  private final HeldStarts held =
      new HeldStarts(starts, gate, new HeldStartResume(launcher, starts, faults));
  private final PendingStart oldest =
      new PendingStart("ABC-42", LaunchRequest.of("ABC-42"), 0L, Placement.PLACED, "waits", null);
  private final PendingStart newest =
      new PendingStart("ABC-43", LaunchRequest.of("ABC-43"), 1L, Placement.PLACED, "waits", null);

  @Test
  void runsTheOldestWaitingStartOnceTheMemoryHasRoom() {
    when(starts.waiting()).thenReturn(List.of(oldest, newest));
    when(gate.shortage()).thenReturn(Optional.empty());
    when(launcher.resumeStart("ABC-42")).thenReturn(Launched.created("ABC-42", "started"));

    held.run();

    verify(launcher).resumeStart("ABC-42");
    verify(starts, never()).failed(any(), anyString());
  }

  @Test
  void runsTheWaitingStartOnceRoomFreesAlthoughNoTaskIsLeftOnTheBoard() {
    when(starts.waiting()).thenReturn(List.of(oldest));
    when(gate.shortage()).thenReturn(Optional.empty());
    when(launcher.resumeStart("ABC-42")).thenReturn(Launched.created("ABC-42", "started"));

    held.runOn(Map.of());

    verify(launcher).resumeStart("ABC-42");
  }

  @Test
  void startsNothingWhileTheMemoryStillHasNoRoom() {
    when(starts.waiting()).thenReturn(List.of(oldest));
    when(gate.shortage()).thenReturn(Optional.of("waits for memory"));

    held.run();

    verifyNoInteractions(launcher);
  }

  @Test
  void startsNothingWhereNoStartWaits() {
    when(starts.waiting()).thenReturn(List.of());
    when(gate.shortage()).thenReturn(Optional.empty());

    held.run();

    verifyNoInteractions(launcher);
  }

  @Test
  @Tag("scenario:shutdown/a-held-start-comes-to-nothing")
  void keepsTheHeldStartTheLateRunRefusedAsInterruptedNamingTheRefusal() {
    when(starts.waiting()).thenReturn(List.of(oldest));
    when(gate.shortage()).thenReturn(Optional.empty());
    when(launcher.resumeStart("ABC-42"))
        .thenReturn(Launched.refused("error: unknown project shop"));

    held.run();

    verify(starts).failed(oldest, "error: unknown project shop");
  }

  @Test
  @Tag("scenario:shutdown/a-held-start-comes-to-nothing")
  void keepsTheHeldStartTheLateRunFailedAsInterruptedNamingTheCause() {
    when(starts.waiting()).thenReturn(List.of(oldest));
    when(gate.shortage()).thenReturn(Optional.empty());
    when(launcher.resumeStart("ABC-42")).thenThrow(new IllegalArgumentException("unknown project"));

    held.run();

    verify(starts).failed(oldest, "unknown project");
  }

  @Test
  void countsTheJobAsFailedWhenTheLateRunThrows() {
    when(starts.waiting()).thenReturn(List.of(oldest));
    when(gate.shortage()).thenReturn(Optional.empty());
    when(launcher.resumeStart("ABC-42")).thenThrow(new IllegalArgumentException("unknown project"));

    held.run();

    assertThat(faults.causes()).containsExactly("unknown project");
  }

  @Test
  void keepsNothingWhereTheLateRunHeldTheStartBackAgain() {
    when(starts.waiting()).thenReturn(List.of(oldest));
    when(gate.shortage()).thenReturn(Optional.empty());
    when(launcher.resumeStart("ABC-42"))
        .thenReturn(Launched.refused(Launched.Reason.WAITING, "waits for memory"));

    held.run();

    verify(starts, never()).failed(any(), anyString());
  }
}
