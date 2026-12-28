package dev.jagt.orchestrator.service.round;

import static dev.jagt.orchestrator.service.round.TestRoundRecordBuilder.roundRecord;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.RedCauses;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class RoundRecordNoFailedJobsTest {

  private final StateService stateService = mock(StateService.class);
  private final RedCauses causes = mock(RedCauses.class);
  private final TestRoundRecordBuilder.Wired w = roundRecord().build(stateService, causes);

  @Test
  @Tag("scenario:refine/a-red-check-names-its-failing-jobs")
  void asksTheHostForNoFailedJobsWhereTheChecksDidNotFail() {
    when(stateService.reducer()).thenReturn(w.reducer());
    when(stateService.task("ABC-1")).thenReturn(Optional.of(w.polling()));

    w.roundRecord()
        .record(
            new RoundReading.Round(
                new TaskProject("ABC-1", "shop"),
                "http://mr/1",
                new ReviewFacts(
                    w.reads().open(),
                    new ReviewFacts.Pipeline("success", "", "https://host.invalid/p/1"),
                    w.reads().noDiscussion()),
                RoundIds.forTree("t1"),
                "",
                w.reads().readAt()));

    verify(causes, never()).failing(any());
  }
}
