package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.git.SweepFetches;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AutoReviewPollsTest {

  @TempDir private Path root;

  private final ReviewSweepService sweep = mock(ReviewSweepService.class);
  private final TaskStops stops = mock(TaskStops.class);
  private final Runnable finished = mock(Runnable.class);

  private AutoReviewPolls polls;

  @BeforeEach
  void pollsRunningItsSweepsOnTheCallingThread() {
    polls =
        new AutoReviewPolls(
            sweep,
            stops,
            Runnable::run,
            stateService().withRoot(root).build(),
            new FakeJobFaults());
  }

  @Test
  void sweepsTheTaskAndThenFinishesWhereItsPollIsDue() {
    when(stops.moveDue("ABC-1")).thenReturn(true);
    when(sweep.sweep("ABC-1")).thenReturn(new SweepResult(SweepResult.Kind.PENDING, "pending"));

    boolean started = polls.start("ABC-1", "ABC-1", 1L, SweepFetches.create(), finished);

    assertThat(started).isTrue();
    verify(sweep).sweep("ABC-1");
    verify(finished).run();
  }

  @Test
  void sweepsNothingWhereTheTaskHoldsStopsOnItsMove() {
    when(stops.moveDue("ABC-1")).thenReturn(false);

    boolean started = polls.start("ABC-1", "ABC-1", 1L, SweepFetches.create(), finished);

    assertThat(started).isFalse();
    verify(sweep, never()).sweep("ABC-1");
  }
}
