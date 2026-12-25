package dev.jagt.orchestrator.service.round;

import static dev.jagt.orchestrator.service.TestReviewAnswerBuilder.reviewAnswer;
import static dev.jagt.orchestrator.service.round.TestRoundReadingBuilder.roundReading;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.repo.MergedRequests;
import dev.jagt.orchestrator.service.repo.OwedRequests;
import dev.jagt.orchestrator.service.review.ReviewRound;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RoundReadingHeadAndAgeTest {

  private final StateService stateService = mock(StateService.class);
  private final ReviewRound reviewReader = mock(ReviewRound.class);
  private final TestRoundReadingBuilder.Wired w =
      roundReading()
          .build(
              stateService,
              reviewReader,
              mock(MergedRequests.class),
              mock(OwedRequests.class),
              mock(UnreadRounds.class));

  @BeforeEach
  void hostNamesEveryRound() {
    when(reviewReader.roundIds(any(), any(), any())).thenReturn(RoundIds.forTree("t1"));
  }

  @Test
  void carriesTheHeadTheTaskHadWhenTheReadBegan() {
    when(stateService.task("ABC-1"))
        .thenReturn(Optional.of(w.oneRepository().withChecks(c -> c.withHead("proj=aaa"))))
        .thenReturn(Optional.of(w.oneRepository().withChecks(c -> c.withHead("proj=bbb"))));
    when(reviewReader.read(w.projects().one(), "http://mr/1")).thenReturn(reviewAnswer().build());

    var read = w.reading().read("ABC-1");

    assertThat(read)
        .isInstanceOfSatisfying(
            RoundReading.Round.class,
            round -> assertThat(round.readAt()).hasToString("Generation[kind=HEAD, at=proj=aaa]"));
  }

  @ParameterizedTest
  @ValueSource(longs = {0L, 1_700_000_100_000L})
  void reportsTheOldestKnownRequestOfMultiRepoTaskAsHowLongTheReviewHasBeenWaiting(
      long apiOpenedAt) {
    when(stateService.task("ABC-1"))
        .thenReturn(
            Optional.of(
                TaskStateBuilder.of(null, null, TaskStatus.CI_POLLING)
                    .repos(
                        List.of(
                            TaskRepo.of("api", "/wt-api").withMrUrl("http://mr/1"),
                            TaskRepo.of("web", "/wt-web").withMrUrl("http://mr/2")))
                    .ticket(tb -> tb.alias("a1"))
                    .build()));
    when(reviewReader.read(w.projects().api(), "http://mr/1"))
        .thenReturn(reviewAnswer().withOpenedAt(apiOpenedAt).withStatus("running").build());
    when(reviewReader.read(w.projects().web(), "http://mr/2"))
        .thenReturn(reviewAnswer().withOpenedAt(1_700_000_000_000L).withStatus("running").build());

    var read = w.reading().read("ABC-1");

    assertThat(read)
        .isInstanceOfSatisfying(
            RoundReading.Round.class,
            round -> assertThat(round.facts().request().openedAt()).isEqualTo(1_700_000_000_000L));
  }

  @Test
  void readsTheOneRequestOfSingleRepositoryTaskAsItsRound() {
    when(stateService.task("ABC-1")).thenReturn(Optional.of(w.oneRepository()));
    ReviewFacts facts =
        new ReviewFacts(
            new ReviewFacts.Request(true, true, false, false, 7),
            new ReviewFacts.Pipeline("success", "", ""),
            new ReviewFacts.Discussion(List.of("rename x"), List.of(), List.of(), 0));
    when(reviewReader.read(w.projects().one(), "http://mr/1"))
        .thenReturn(new Answer<>(Optional.of(facts), TokenUsage.NONE));

    var read = w.reading().read("ABC-1");

    assertThat(read)
        .isInstanceOfSatisfying(
            RoundReading.Round.class,
            round -> {
              assertThat(round.mrUrl()).isEqualTo("http://mr/1");
              assertThat(round.facts()).isEqualTo(facts);
            });
  }
}
