package dev.jagt.orchestrator.job.session.held;

import static dev.jagt.orchestrator.job.session.held.TestPendingStartBuilder.pendingStart;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.task.launch.Launched;
import dev.jagt.orchestrator.task.launch.PendingStart;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("scenario:shutdown/the-oldest-held-start-faults")
class HeldStartsFaultTest {

  private final HeldStartsWorldModel world = HeldStartsWorldModel.of();

  @BeforeEach
  void bothStartsWaitAndMemoryHasRoom() {
    when(world.starts().waiting()).thenReturn(List.of(world.oldest(), world.newest()));
    when(world.gate().shortage()).thenReturn(Optional.empty());
    when(world.launcher().resumeStart("ABC-43")).thenReturn(Launched.created("ABC-43", "started"));
  }

  @Test
  void runsTheNextStartWhereTheOldestThrowsAnUncheckedIoFailure() {
    when(world.launcher().resumeStart("ABC-42"))
        .thenThrow(new UncheckedIOException("disk gone", new IOException("disk gone")));

    JobOutcome outcome = world.held().run();

    verify(world.starts()).failed(any(), anyString());
    verify(world.launcher()).resumeStart("ABC-43");
    assertThat(outcome).isEqualTo(JobOutcome.ran());
  }

  @Test
  void runsTheNextStartWhereTheOldestCannotBeKeptAsInterrupted() {
    when(world.launcher().resumeStart("ABC-42"))
        .thenThrow(new IllegalArgumentException("unknown project"));
    doThrow(new UncheckedIOException("read-only", new IOException("read-only")))
        .when(world.starts())
        .failed(world.oldest(), "unknown project");

    world.held().run();

    verify(world.launcher()).resumeStart("ABC-43");
  }

  @Test
  void runsTheNextStartWhereTheOldestRefusedAndCannotBeKept() {
    when(world.launcher().resumeStart("ABC-42"))
        .thenReturn(Launched.refused("error: unknown project"));
    doThrow(new IllegalStateException("record unreadable"))
        .when(world.starts())
        .failed(world.oldest(), "error: unknown project");

    world.held().run();

    verify(world.launcher()).resumeStart("ABC-43");
  }

  @Test
  void reportsTheFirstFaultWhereNoStartRuns() {
    when(world.launcher().resumeStart("ABC-42"))
        .thenThrow(new IllegalArgumentException("unknown project"));
    when(world.launcher().resumeStart("ABC-43"))
        .thenThrow(new IllegalStateException("no worktree"));

    JobOutcome outcome = world.held().run();

    assertThat(outcome).isEqualTo(JobOutcome.faulted("unknown project"));
  }

  @Test
  void leavesTheStartAfterTheNextWaitingOnceTheNextRan() {
    PendingStart third = pendingStart().withKey("ABC-44").withStartedAt(2L).build();
    when(world.launcher().resumeStart("ABC-42"))
        .thenThrow(new IllegalArgumentException("unknown project"));
    when(world.starts().waiting()).thenReturn(List.of(world.oldest(), world.newest(), third));

    world.held().run();

    verify(world.launcher(), never()).resumeStart("ABC-44");
  }
}
