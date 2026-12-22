package dev.jagt.orchestrator.service.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.observe.HostId;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ReviewRoundIdsTest {

  private final ReviewRoundWorldModel world = ReviewRoundWorldModel.of();
  private final CodeHost host = world.host();
  private final ReviewRound round = world.round();
  private final TaskProject task = new TaskProject("ABC-1", "proj");

  @Test
  void asksTheHostForTheFailingJobsOfThePipelineWhileTheChecksAreRed() {
    ReviewFacts red =
        new ReviewFacts(
            new ReviewFacts.Request(true, false, false, false, 7),
            new ReviewFacts.Pipeline("failed", "unit-tests", "http://pipe/1"),
            new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0));
    RoundIds named =
        new RoundIds.Read(List.of(), Optional.of(new HostId("c0ffee")), List.of(new HostId("9")));
    when(host.roundIds("proj", "http://mr/1", "http://pipe/1")).thenReturn(named);

    RoundIds ids = round.roundIds(task, "http://mr/1", red);

    assertThat(ids).isEqualTo(named);
  }

  @Test
  void leavesTheIdsUnreadWhereRedChecksNameNoFailingJob() {
    ReviewFacts red =
        new ReviewFacts(
            new ReviewFacts.Request(true, false, false, false, 7),
            new ReviewFacts.Pipeline("failed", "unit-tests", "http://pipe/1"),
            new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0));
    when(host.roundIds("proj", "http://mr/1", "http://pipe/1"))
        .thenReturn(new RoundIds.Read(List.of(), Optional.of(new HostId("c0ffee")), List.of()));

    RoundIds ids = round.roundIds(task, "http://mr/1", red);

    assertThat(ids).isEqualTo(RoundIds.unread(Observation.Cause.UNPARSED));
  }

  @Test
  void asksTheHostForNoJobsWhileTheChecksAreGreen() {
    ReviewFacts green =
        new ReviewFacts(
            new ReviewFacts.Request(true, false, false, false, 7),
            new ReviewFacts.Pipeline("success", "", "http://pipe/1"),
            new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0));
    RoundIds named = new RoundIds.Read(List.of(), Optional.of(new HostId("c0ffee")), List.of());
    when(host.roundIds("proj", "http://mr/1", "")).thenReturn(named);

    RoundIds ids = round.roundIds(task, "http://mr/1", green);

    assertThat(ids).isEqualTo(named);
  }
}
