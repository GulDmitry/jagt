package dev.jagt.orchestrator.service.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TestStateServiceBuilder;
import dev.jagt.orchestrator.service.repo.MergedRequests;
import dev.jagt.orchestrator.service.repo.OwedRequests;
import dev.jagt.orchestrator.service.round.RoundOutcome;
import dev.jagt.orchestrator.service.round.RoundReading;
import dev.jagt.orchestrator.service.round.UnreadRounds;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.HostId;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReviewSweepServiceRepositoriesTest {

  @Test
  void relaysTheOtherRequestsThreadsWhereThePrimaryRepositoryHoldsNoChange(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of(null, null, TaskStatus.CI_POLLING)
            .repos(
                List.of(
                    TaskRepo.of("api", "/wt-api"),
                    new TaskRepo("web", "/wt-web", "git@host:g/web.git", "http://mr/web")))
            .ticket(tb -> tb.alias("a1"))
            .build());
    ReviewFacts threads =
        new ReviewFacts(
            new ReviewFacts.Request(true, false, false, false, 0),
            new ReviewFacts.Pipeline("success", "", ""),
            new ReviewFacts.Discussion(List.of("rename the field"), List.of(), List.of(), 0));
    ReviewRound reviewRound = mock(ReviewRound.class);
    when(reviewRound.read(new TaskProject("ABC-42", "web"), "http://mr/web"))
        .thenReturn(new Answer<>(Optional.of(threads), TokenUsage.NONE));
    when(reviewRound.roundIds(new TaskProject("ABC-42", "web"), "http://mr/web", threads))
        .thenReturn(
            new RoundIds.Read(
                List.of(new RoundIds.OpenThread(new HostId("t1"), new HostId("n1"))),
                Optional.empty(),
                List.of()));
    RoundOutcome outcome = mock(RoundOutcome.class);
    when(outcome.settle(
            argThat(round ->
                "ABC-42".equals(round.task().taskId())
                    && "web".equals(round.task().project())
                    && "http://mr/web".equals(round.mrUrl())
                    && round.facts().equals(threads))))
        .thenReturn(
            new ReviewSweepService.SweepResult(
                ReviewSweepService.SweepResult.Kind.RELAYED, "relayed"));
    ReviewSweepService sweep =
        new ReviewSweepService(
            state,
            new RoundReading(
                state,
                reviewRound,
                mock(MergedRequests.class),
                mock(OwedRequests.class),
                mock(UnreadRounds.class)),
            outcome);

    var result = sweep.sweep("ABC-42");

    assertThat(result.kind()).isEqualTo(ReviewSweepService.SweepResult.Kind.RELAYED);
  }
}
