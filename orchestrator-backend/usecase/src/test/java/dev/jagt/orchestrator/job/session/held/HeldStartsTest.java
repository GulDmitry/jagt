package dev.jagt.orchestrator.job.session.held;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.service.TaskLauncher;
import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.service.launch.pending.PendingStarts;
import dev.jagt.orchestrator.task.launch.Launched;
import dev.jagt.orchestrator.task.launch.PendingStart;
import dev.jagt.orchestrator.task.observe.Writing;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("scenario:server-environment/a-start-waits-for-memory")
class HeldStartsTest {

  private final HeldStartsWorldModel world = HeldStartsWorldModel.of();
  private final PendingStarts starts = world.starts();
  private final StartGate gate = world.gate();
  private final TaskLauncher launcher = world.launcher();
  private final HeldStarts held = world.held();
  private final PendingStart oldest = world.oldest();
  private final PendingStart newest = world.newest();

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

    JobOutcome outcome = held.run();

    assertThat(outcome).isEqualTo(JobOutcome.faulted("unknown project"));
  }

  @Test
  @Tag("scenario:shutdown/a-held-start-cannot-be-kept")
  void countsTheJobAsFailedWhereTheRefusedStartCannotBeKept() {
    when(starts.waiting()).thenReturn(List.of(oldest));
    when(gate.shortage()).thenReturn(Optional.empty());
    when(launcher.resumeStart("ABC-42"))
        .thenReturn(Launched.refused("error: unknown project shop"));
    when(starts.failed(oldest, "error: unknown project shop"))
        .thenReturn(new Writing.Unwritten("disk full"));

    JobOutcome outcome = held.run();

    assertThat(outcome).isEqualTo(JobOutcome.faulted("disk full"));
  }

  @Test
  void namesBothCausesWhereTheThrowingStartCannotBeKept() {
    when(starts.waiting()).thenReturn(List.of(oldest));
    when(gate.shortage()).thenReturn(Optional.empty());
    when(launcher.resumeStart("ABC-42")).thenThrow(new IllegalArgumentException("unknown project"));
    when(starts.failed(oldest, "unknown project")).thenReturn(new Writing.Unwritten("disk full"));

    JobOutcome outcome = held.run();

    assertThat(outcome).isEqualTo(JobOutcome.faulted("unknown project; not kept: disk full"));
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
