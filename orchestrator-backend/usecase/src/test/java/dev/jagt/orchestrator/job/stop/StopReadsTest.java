package dev.jagt.orchestrator.job.stop;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.service.round.RoundReading;
import dev.jagt.orchestrator.service.round.RoundRecord;
import dev.jagt.orchestrator.service.stop.StopEndings;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.util.List;
import org.junit.jupiter.api.Test;

class StopReadsTest {

  private final RoundReading reading = mock(RoundReading.class);
  private final StopEndings stops = mock(StopEndings.class);
  private final RoundRecord record = mock(RoundRecord.class);
  private final StopReads reads = new StopReads(reading, stops, record);

  @Test
  void offersTheStopTheCheckVerdictOfRequestItCouldRead() {
    when(reading.read("ABC-42"))
        .thenReturn(
            new RoundReading.Round(
                new TaskProject("ABC-42", "shop"),
                "http://mr/1",
                new ReviewFacts(
                    new ReviewFacts.Request(true, false, false, false, 0),
                    new ReviewFacts.Pipeline("success", "", ""),
                    new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0)),
                RoundIds.unread(Observation.Cause.UNPARSED),
                "",
                new Generation(Generation.Kind.HEAD, "")));

    reads.probe("ABC-42");

    verify(stops).endOnRead("ABC-42", Pipeline.GREEN);
    verifyNoMoreInteractions(stops);
  }

  @Test
  void keepsTheStopWhereTheRequestCouldNotBeRead() {
    when(reading.read("ABC-42"))
        .thenReturn(
            new RoundReading.Refused(
                new ReviewSweepService.SweepResult(
                    ReviewSweepService.SweepResult.Kind.UNREADABLE, "error: read failed")));

    reads.probe("ABC-42");

    verifyNoInteractions(record);
    verify(stops, never()).endOnRead(any(), any());
  }

  @Test
  void keepsWhatItReadOnTheTaskWhereTheReadEndsTheStop() {
    ReviewFacts green =
        new ReviewFacts(
            new ReviewFacts.Request(true, true, false, false, 0),
            new ReviewFacts.Pipeline("success", "", ""),
            new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0));
    when(reading.read("ABC-42"))
        .thenReturn(
            new RoundReading.Round(
                new TaskProject("ABC-42", "shop"),
                "http://mr/1",
                green,
                RoundIds.unread(Observation.Cause.FAILED),
                "",
                new Generation(Generation.Kind.HEAD, "")));

    reads.probe("ABC-42");

    verify(record).recordListed("ABC-42", green, "", new Generation(Generation.Kind.HEAD, ""));
  }

  @Test
  void asksTheStopToEndWhereTheHostSaysTheRequestIsGone() {
    when(reading.read("ABC-42"))
        .thenReturn(
            new RoundReading.Refused(
                new ReviewSweepService.SweepResult(
                    ReviewSweepService.SweepResult.Kind.GONE, "error: no such request"),
                "http://mr/1"));

    reads.probe("ABC-42");

    verify(stops).endOnRefusal("ABC-42", ReviewSweepService.SweepResult.Kind.GONE, "http://mr/1");
  }
}
