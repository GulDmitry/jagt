package dev.jagt.orchestrator.service.round;

import static dev.jagt.orchestrator.service.round.TestRoundRecordBuilder.roundRecord;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.AppliedMove;
import dev.jagt.orchestrator.flow.HostMove;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.service.RedCauses;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.JobName;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RoundRecordFailingJobsTest {

  private final RedCauses causes = mock(RedCauses.class);
  private final StateService stateService = mock(StateService.class);
  private final TestRoundRecordBuilder.Wired w = roundRecord().build(stateService, causes);
  private final ArgumentCaptor<BiFunction<TaskReducer, TaskState, TaskState>> stamped =
      ArgumentCaptor.captor();

  @Test
  @Tag("scenario:refine/a-red-check-names-its-failing-jobs")
  void namesTheFailedJobsOnTheMoveWhereTheChecksAreRed() {
    RoundReading.Round round =
        new RoundReading.Round(
            new TaskProject("ABC-1", "shop"),
            "http://mr/1",
            new ReviewFacts(
                w.reads().open(),
                new ReviewFacts.Pipeline("failed", "", "https://host.invalid/p/1"),
                w.reads().noDiscussion()),
            RoundIds.forTree("t1"),
            "",
            w.reads().readAt());
    when(stateService.reducer()).thenReturn(w.reducer());
    when(stateService.task("ABC-1")).thenReturn(Optional.of(w.polling()));
    when(causes.failing(round)).thenReturn(List.of(new JobName("lint"), new JobName("unit-tests")));

    w.roundRecord().record(round);

    verify(stateService).reduce(eq("ABC-1"), stamped.capture());
    var _ = stamped.getValue().apply(w.reducer(), w.polling());
    assertThat(w.journal())
        .map(AppliedMove::move)
        .filteredOn(HostMove.ChecksRead.class::isInstance)
        .map(move -> ((HostMove.ChecksRead) move).failing())
        .containsExactly(List.of(new JobName("lint"), new JobName("unit-tests")));
  }
}
