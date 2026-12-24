package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.AppliedMove;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.HostMove;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.JobName;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.testing.FakeClock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RoundRecordFailingJobsTest {

  private final List<AppliedMove> journal = new ArrayList<>();
  private final TaskReducer reducer =
      new TaskReducer(
          new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, journal::add);
  private final StateService stateService = mock(StateService.class);
  private final RedCauses causes = mock(RedCauses.class);
  private final RoundRecord roundRecord = new RoundRecord(stateService, new FakeClock(), causes);
  private final TaskState polling =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build();
  private final ArgumentCaptor<BiFunction<TaskReducer, TaskState, TaskState>> stamped =
      ArgumentCaptor.captor();
  private final ReviewFacts.Discussion noDiscussion =
      new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0);
  private final ReviewFacts.Request openRequest =
      new ReviewFacts.Request(true, false, false, false, 0);
  private final Generation readAt = new Generation(Generation.Kind.HEAD, "");

  @Test
  @Tag("scenario:refine/a-red-check-names-its-failing-jobs")
  void namesTheFailedJobsOnTheMoveWhereTheChecksAreRed() {
    RoundReading.Round round =
        new RoundReading.Round(
            new TaskProject("ABC-1", "shop"),
            "http://mr/1",
            new ReviewFacts(
                openRequest,
                new ReviewFacts.Pipeline("failed", "", "https://host.invalid/p/1"),
                noDiscussion),
            RoundIds.forTree("t1"),
            "",
            readAt);
    when(stateService.reducer()).thenReturn(reducer);
    when(stateService.task("ABC-1")).thenReturn(Optional.of(polling));
    when(causes.failing(round)).thenReturn(List.of(new JobName("lint"), new JobName("unit-tests")));

    roundRecord.record(round);

    verify(stateService).reduce(eq("ABC-1"), stamped.capture());
    var _ = stamped.getValue().apply(reducer, polling);
    assertThat(journal)
        .map(AppliedMove::move)
        .filteredOn(HostMove.ChecksRead.class::isInstance)
        .map(move -> ((HostMove.ChecksRead) move).failing())
        .containsExactly(List.of(new JobName("lint"), new JobName("unit-tests")));
  }

  @Test
  @Tag("scenario:refine/a-red-check-names-its-failing-jobs")
  void asksTheHostForNoFailedJobsWhereTheChecksDidNotFail() {
    when(stateService.reducer()).thenReturn(reducer);
    when(stateService.task("ABC-1")).thenReturn(Optional.of(polling));

    roundRecord.record(
        new RoundReading.Round(
            new TaskProject("ABC-1", "shop"),
            "http://mr/1",
            new ReviewFacts(
                openRequest,
                new ReviewFacts.Pipeline("success", "", "https://host.invalid/p/1"),
                noDiscussion),
            RoundIds.forTree("t1"),
            "",
            readAt));

    verify(causes, never()).failing(any());
  }
}
