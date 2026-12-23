package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestReviewFactsAnswerBuilder.reviewFactsAnswer;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.service.repo.MergedRequests;
import dev.jagt.orchestrator.service.repo.OwedRequests;
import dev.jagt.orchestrator.service.review.ReviewRound;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RoundReadingHostMergedTest {

  private final ReviewRound reviewRound = mock(ReviewRound.class);
  private final MergedRequests mergedRequests = mock(MergedRequests.class);

  @Test
  void squashMergedRequestIsSeenMergedByTheHostsWord(@TempDir Path root) {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
            .ticket(tb -> tb.alias("a1"))
            .build());
    RoundReading reading =
        new RoundReading(
            state, reviewRound, mergedRequests, mock(OwedRequests.class), mock(UnreadRounds.class));
    when(reviewRound.read(new TaskProject("ABC-1", "proj"), "http://mr/1"))
        .thenReturn(reviewFactsAnswer().withMerged(true).build());

    reading.read("ABC-1");

    verify(mergedRequests)
        .hostSaidMerged("ABC-1", "proj", new Generation(Generation.Kind.ROUND, "http://mr/1"));
  }

  @Test
  void roundIsApprovedWhenOnlyTheOpenRequestIsApproved(@TempDir Path root) {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("api", "/wt-api", TaskStatus.REVIEWED)
            .repos(
                List.of(
                    new TaskRepo("api", "/wt-api", null, "http://mr/api", null, null),
                    new TaskRepo("specs", "/wt-specs", null, "http://mr/specs", true, true)))
            .ticket(tb -> tb.alias("a1"))
            .build());
    RoundReading reading =
        new RoundReading(
            state, reviewRound, mergedRequests, mock(OwedRequests.class), mock(UnreadRounds.class));
    when(reviewRound.read(new TaskProject("ABC-1", "api"), "http://mr/api"))
        .thenReturn(reviewFactsAnswer().withApproved(true).build());
    when(reviewRound.read(new TaskProject("ABC-1", "specs"), "http://mr/specs"))
        .thenReturn(reviewFactsAnswer().withMerged(true).build());
    when(reviewRound.roundIds(any(), any(), any()))
        .thenReturn(new RoundIds.Read(List.of(), Optional.empty(), List.of()));

    RoundReading.ReadOutcome outcome = reading.read("ABC-1");

    assertThat(((RoundReading.Round) outcome).facts().request().approved()).isTrue();
  }
}
