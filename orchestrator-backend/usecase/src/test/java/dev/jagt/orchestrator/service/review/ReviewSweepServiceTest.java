package dev.jagt.orchestrator.service.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.round.RoundOutcome;
import dev.jagt.orchestrator.service.round.RoundReading;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReviewSweepServiceTest {

  private final StateService stateService = mock(StateService.class);
  private final RoundReading reading = mock(RoundReading.class);
  private final RoundOutcome outcome = mock(RoundOutcome.class);
  private final ReviewSweepService sweep = new ReviewSweepService(stateService, reading, outcome);

  @BeforeEach
  void taskWhoseIdIsItsOwn() {
    when(stateService.canonicalTaskId(anyString())).thenAnswer(call -> call.getArgument(0));
  }

  @Test
  void settlesTheRoundItRead() {
    ReviewFacts facts =
        new ReviewFacts(
            new ReviewFacts.Request(true, true, false, false, 0),
            new ReviewFacts.Pipeline("success", "", ""),
            new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0));
    when(reading.read("ABC-1"))
        .thenReturn(
            new RoundReading.Round(
                new TaskProject("ABC-1", "shop"),
                "http://mr/1",
                facts,
                RoundIds.unread(Observation.Cause.FAILED),
                "",
                new Generation(Generation.Kind.HEAD, "")));
    when(outcome.settle(
            new RoundReading.Round(
                new TaskProject("ABC-1", "shop"),
                "http://mr/1",
                facts,
                RoundIds.unread(Observation.Cause.FAILED),
                "",
                new Generation(Generation.Kind.HEAD, ""))))
        .thenReturn(
            new ReviewSweepService.SweepResult(
                ReviewSweepService.SweepResult.Kind.APPROVED, "approved"));

    var result = sweep.sweep("ABC-1");

    assertThat(result.kind()).isEqualTo(ReviewSweepService.SweepResult.Kind.APPROVED);
  }

  @Test
  void judgesNothingWhereThereIsNoRoundToRead() {
    when(reading.read("ABC-1"))
        .thenReturn(
            new RoundReading.Refused(
                new ReviewSweepService.SweepResult(
                    ReviewSweepService.SweepResult.Kind.UNREADABLE,
                    "error: read failed: http://mr/1")));

    var result = sweep.sweep("ABC-1");

    assertThat(result.kind()).isEqualTo(ReviewSweepService.SweepResult.Kind.UNREADABLE);
    verifyNoInteractions(outcome);
  }

  @Test
  void refusesSecondSweepOfTaskWhileTheFirstIsStillRunning() {
    var reentrant = new AtomicReference<ReviewSweepService.SweepResult>();
    when(reading.read("ABC-1"))
        .thenAnswer(_ -> {
          reentrant.set(sweep.sweep("ABC-1"));
          return new RoundReading.Refused(
              new ReviewSweepService.SweepResult(
                  ReviewSweepService.SweepResult.Kind.PENDING, "waiting"));
        });

    sweep.sweep("ABC-1");

    assertThat(reentrant.get().kind()).isEqualTo(ReviewSweepService.SweepResult.Kind.IN_FLIGHT);
    assertThat(reentrant.get().message()).contains("already running");
    verify(reading, times(1)).read("ABC-1");
  }

  @Test
  void guardsAnAliasAndItsTaskIdAsOneAndTheSameSweep() {
    var reentrant = new AtomicReference<ReviewSweepService.SweepResult>();
    when(stateService.canonicalTaskId("a1")).thenReturn("ABC-1");
    when(reading.read("ABC-1"))
        .thenAnswer(_ -> {
          reentrant.set(sweep.sweep("a1"));
          return new RoundReading.Refused(
              new ReviewSweepService.SweepResult(
                  ReviewSweepService.SweepResult.Kind.PENDING, "waiting"));
        });

    sweep.sweep("ABC-1");

    assertThat(reentrant.get().kind()).isEqualTo(ReviewSweepService.SweepResult.Kind.IN_FLIGHT);
  }

  @Test
  void sweepsAgainOnceThePreviousSweepHasFinished() {
    when(reading.read("ABC-1"))
        .thenReturn(
            new RoundReading.Refused(
                new ReviewSweepService.SweepResult(
                    ReviewSweepService.SweepResult.Kind.PENDING, "waiting")));

    sweep.sweep("ABC-1");
    var second = sweep.sweep("ABC-1");

    assertThat(second.kind()).isNotEqualTo(ReviewSweepService.SweepResult.Kind.IN_FLIGHT);
    verify(reading, times(2)).read("ABC-1");
  }
}
