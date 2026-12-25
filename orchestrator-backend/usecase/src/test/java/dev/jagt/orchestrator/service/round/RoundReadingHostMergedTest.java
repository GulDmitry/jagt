package dev.jagt.orchestrator.service.round;

import static dev.jagt.orchestrator.service.TestReviewFactsAnswerBuilder.reviewFactsAnswer;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.service.StateService;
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
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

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

  static Stream<Arguments> tracksBesideTheOpenRequest() {
    TaskRepo api = new TaskRepo("api", "/wt-api", null, "http://mr/api", null, null);
    TaskRepo specs = new TaskRepo("specs", "/wt-specs", null, "http://mr/specs", true, true);
    return Stream.of(
        Arguments.of("a merged request", List.of(api, specs)),
        Arguments.of(
            "a merged request and a hostless repository",
            List.of(api, specs, TaskRepo.of("docs", "/wt-docs"))));
  }

  @ParameterizedTest(name = "beside {0}")
  @MethodSource("tracksBesideTheOpenRequest")
  void roundIsApprovedWhenOnlyTheOpenRequestIsApproved(
      String situation, List<TaskRepo> repos, @TempDir Path root) {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("api", "/wt-api", TaskStatus.REVIEWED)
            .repos(repos)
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
    verify(reviewRound, never()).read(eq(new TaskProject("ABC-1", "docs")), any());
  }
}
