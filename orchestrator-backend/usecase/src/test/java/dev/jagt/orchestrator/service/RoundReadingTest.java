package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestChangeUnreadBuilder.changeUnread;
import static dev.jagt.orchestrator.service.TestReviewAnswerBuilder.reviewAnswer;
import static dev.jagt.orchestrator.service.TestWebWithoutRequestTaskBuilder.webWithoutRequestTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.repo.MergedRequests;
import dev.jagt.orchestrator.service.repo.OwedRequests;
import dev.jagt.orchestrator.service.review.ReviewRound;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RoundReadingTest {

  private static final Answer<ReviewFacts> UNREADABLE =
      new Answer<>(Optional.empty(), TokenUsage.NONE);

  private final TaskRepo api = new TaskRepo("api", "/wt", "git@host:g/api.git", "http://mr/api");
  private final TaskRepo web =
      new TaskRepo("web", "/web-wt", "git@host:g/web.git", "http://mr/web");
  private final TaskState bothRepos =
      TaskStateBuilder.of(null, null, TaskStatus.CI_POLLING)
          .repos(List.of(api, web))
          .ticket(tb -> tb.alias("a1"))
          .build();
  private final TaskState oneRepository =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
          .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
          .ticket(tb -> tb.alias("a1"))
          .build();
  private final StateService stateService = mock(StateService.class);
  private final ReviewRound reviewReader = mock(ReviewRound.class);
  private final MergedRequests mergedRequests = mock(MergedRequests.class);
  private final OwedRequests owed = mock(OwedRequests.class);
  private final RoundReading reading =
      new RoundReading(stateService, reviewReader, mergedRequests, owed, mock(UnreadRounds.class));
  private final TaskProject apiProject = new TaskProject("ABC-1", "api");
  private final TaskProject webProject = new TaskProject("ABC-1", "web");
  private final TaskProject oneProject = new TaskProject("ABC-1", "proj");

  @org.junit.jupiter.api.BeforeEach
  void hostNamesEveryRound() {
    when(reviewReader.roundIds(any(), any(), any()))
        .thenReturn(dev.jagt.orchestrator.task.observe.RoundIds.forTree("t1"));
  }

  @Nested
  class NoRequestAndUnreadable {
    @Test
    void saysThereIsNoRequestToReadWithoutTouchingTheCodeHost() {
      when(stateService.task("ABC-1"))
          .thenReturn(Optional.of(aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build()));

      var read = reading.read("ABC-1");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Refused.class,
              refused ->
                  assertThat(refused.result().kind())
                      .isEqualTo(ReviewSweepService.SweepResult.Kind.NO_MR));
      verifyNoInteractions(reviewReader);
    }

    @Test
    void doesNotCallRoundCleanWhileOneRepositoryHasNoRequestAtAll() {
      when(stateService.task("ABC-1")).thenReturn(Optional.of(webWithoutRequestTask(api).build()));
      when(owed.owingRequest(any())).thenReturn(List.of("web"));

      var read = reading.read("ABC-1");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Refused.class,
              refused -> {
                assertThat(refused.result().kind())
                    .isEqualTo(ReviewSweepService.SweepResult.Kind.PENDING);
                assertThat(refused.result().message()).contains("no request in web");
              });
      verifyNoInteractions(reviewReader);
    }

    @Test
    void readsNoRoundButNamesRepositoryWhoseChangesGitCannotRead() {
      when(stateService.task("ABC-1")).thenReturn(Optional.of(webWithoutRequestTask(api).build()));
      when(owed.owingRequest(any())).thenThrow(changeUnread().build());

      var read = reading.read("ABC-1");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Refused.class,
              refused -> {
                assertThat(refused.result().kind())
                    .isEqualTo(ReviewSweepService.SweepResult.Kind.UNREADABLE);
                assertThat(refused.result().message()).contains("web", "FAILED");
              });
      verifyNoInteractions(reviewReader);
    }

    @Test
    void waitsOnNoRequestFromRepositoryWithNoCodeHostWhateverRoundCameAfterItsPush() {
      when(stateService.task("ABC-1"))
          .thenReturn(
              Optional.of(
                  TaskStateBuilder.of(null, null, TaskStatus.CI_POLLING)
                      .repos(List.of(api, new TaskRepo("web", "/web-wt", null, null)))
                      .ticket(tb -> tb.alias("a1"))
                      .build()));
      when(owed.owingRequest(any())).thenReturn(List.of());
      when(reviewReader.read(apiProject, "http://mr/api")).thenReturn(UNREADABLE);

      var read = reading.read("ABC-1");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Refused.class,
              refused ->
                  assertThat(refused.result().kind())
                      .isEqualTo(ReviewSweepService.SweepResult.Kind.UNREADABLE));
    }

    @Test
    void reportsAnUnreadableReviewInsteadOfTreatingItAsClean() {
      when(stateService.task("ABC-1")).thenReturn(Optional.of(oneRepository));
      when(reviewReader.read(oneProject, "http://mr/1")).thenReturn(UNREADABLE);

      var read = reading.read("ABC-1");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Refused.class,
              refused ->
                  assertThat(refused.result().kind())
                      .isEqualTo(ReviewSweepService.SweepResult.Kind.UNREADABLE));
    }

    @Test
    void namesWhatStoppedAnUnreadableReviewOnOneLine() {
      when(stateService.task("ABC-1")).thenReturn(Optional.of(oneRepository));
      when(reviewReader.read(oneProject, "http://mr/1"))
          .thenReturn(
              new Answer<>(
                  Optional.empty(),
                  TokenUsage.NONE,
                  "tracker server failed to connect\n(CONNECT_TIMEOUT)"));

      var read = reading.read("ABC-1");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Refused.class,
              refused ->
                  assertThat(refused.result().message())
                      .isEqualTo(
                          "error: read failed: http://mr/1 — tracker server failed to connect"
                              + " (CONNECT_TIMEOUT)"));
    }
  }

  @Nested
  class MultiRepoSweep {
    @Test
    void failsTheWholeSweepWhenOneRepositoriesRequestCannotBeRead() {
      when(stateService.task("ABC-1")).thenReturn(Optional.of(bothRepos));
      when(reviewReader.read(apiProject, "http://mr/api"))
          .thenReturn(reviewAnswer().withApproved(true).build());
      when(reviewReader.read(webProject, "http://mr/web")).thenReturn(UNREADABLE);

      var read = reading.read("ABC-1");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Refused.class,
              refused ->
                  assertThat(refused.result().kind())
                      .isEqualTo(ReviewSweepService.SweepResult.Kind.UNREADABLE));
    }

    @Test
    void keepsThreadWaitingOnTheReviewerInOneOfSeveralRepositories() {
      when(stateService.task("ABC-1")).thenReturn(Optional.of(bothRepos));
      when(reviewReader.read(apiProject, "http://mr/api")).thenReturn(reviewAnswer().build());
      when(reviewReader.read(webProject, "http://mr/web"))
          .thenReturn(
              reviewAnswer()
                  .withDiscussion(
                      new ReviewFacts.Discussion(
                          List.of(), List.of("mia: Why?\nagent: Because."), List.of(), 0))
                  .build());

      var read = reading.read("ABC-1");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Round.class,
              round ->
                  assertThat(round.facts().discussion().awaitingReviewer())
                      .containsExactly("[web] mia: Why?\nagent: Because."));
    }

    @Test
    void holdsTaskBackWhileOneOfItsRepositoriesIsStillBuilding() {
      when(stateService.task("ABC-1")).thenReturn(Optional.of(bothRepos));
      when(reviewReader.read(apiProject, "http://mr/api")).thenReturn(reviewAnswer().build());
      when(reviewReader.read(webProject, "http://mr/web"))
          .thenReturn(reviewAnswer().withStatus("running").build());

      var read = reading.read("ABC-1");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Round.class,
              round -> assertThat(round.facts().pipeline().status()).isEqualTo("running"));
    }

    @Test
    void isApprovedOnlyWhenEveryRepositoryIs() {
      when(stateService.task("ABC-1")).thenReturn(Optional.of(bothRepos));
      when(reviewReader.read(apiProject, "http://mr/api"))
          .thenReturn(reviewAnswer().withApproved(true).build());
      when(reviewReader.read(webProject, "http://mr/web")).thenReturn(reviewAnswer().build());

      var read = reading.read("ABC-1");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Round.class,
              round -> assertThat(round.facts().request().approved()).isFalse());
    }

    @Test
    void namesTheRepositoryEachThreadCameFrom() {
      when(stateService.task("ABC-1")).thenReturn(Optional.of(bothRepos));
      when(reviewReader.read(apiProject, "http://mr/api"))
          .thenReturn(
              reviewAnswer()
                  .withDiscussion(
                      new ReviewFacts.Discussion(
                          List.of("http://mr/api#note_1\nbot: tighten this"),
                          List.of(),
                          List.of(),
                          0))
                  .build());
      when(reviewReader.read(webProject, "http://mr/web"))
          .thenReturn(
              reviewAnswer()
                  .withDiscussion(
                      new ReviewFacts.Discussion(
                          List.of("http://mr/web#note_2\nbot: rename that"),
                          List.of(),
                          List.of(),
                          0))
                  .build());

      var read = reading.read("ABC-1");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Round.class,
              round ->
                  assertThat(round.facts().discussion().threads())
                      .containsExactly(
                          "[api] http://mr/api#note_1\nbot: tighten this",
                          "[web] http://mr/web#note_2\nbot: rename that"));
    }

    @Test
    void quotesTheLogOfTheRepositoryThatFailedRatherThanOfTheGreenOne() {
      when(stateService.task("ABC-1")).thenReturn(Optional.of(bothRepos));
      when(reviewReader.read(apiProject, "http://mr/api")).thenReturn(reviewAnswer().build());
      when(reviewReader.read(webProject, "http://mr/web"))
          .thenReturn(
              reviewAnswer()
                  .withStatus("failed")
                  .withFailure("lint: unused import Widget")
                  .build());

      var read = reading.read("ABC-1");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Round.class,
              round ->
                  assertThat(round.facts().pipeline().failure())
                      .isEqualTo("[web] lint: unused import Widget"));
    }

    @Test
    void carriesTheProjectWhosePipelineTheRoundsChecksAre() {
      when(stateService.task("ABC-1")).thenReturn(Optional.of(bothRepos));
      when(reviewReader.read(apiProject, "http://mr/api")).thenReturn(reviewAnswer().build());
      when(reviewReader.read(webProject, "http://mr/web"))
          .thenReturn(
              reviewAnswer()
                  .withStatus("failed")
                  .withFailure("lint")
                  .withUrl("http://pipe/web")
                  .build());

      var read = reading.read("ABC-1");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Round.class,
              round -> assertThat(round.task().project()).isEqualTo("web"));
    }
  }

  @Nested
  class RoundHeadAndAge {
    @Test
    void carriesTheHeadTheTaskHadWhenTheReadBegan() {
      when(stateService.task("ABC-1"))
          .thenReturn(Optional.of(oneRepository.withChecks(c -> c.withHead("proj=aaa"))))
          .thenReturn(Optional.of(oneRepository.withChecks(c -> c.withHead("proj=bbb"))));
      when(reviewReader.read(oneProject, "http://mr/1")).thenReturn(reviewAnswer().build());

      var read = reading.read("ABC-1");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Round.class,
              round ->
                  assertThat(round.readAt()).hasToString("Generation[kind=HEAD, at=proj=aaa]"));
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
      when(reviewReader.read(apiProject, "http://mr/1"))
          .thenReturn(reviewAnswer().withOpenedAt(apiOpenedAt).withStatus("running").build());
      when(reviewReader.read(webProject, "http://mr/2"))
          .thenReturn(
              reviewAnswer().withOpenedAt(1_700_000_000_000L).withStatus("running").build());

      var read = reading.read("ABC-1");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Round.class,
              round ->
                  assertThat(round.facts().request().openedAt()).isEqualTo(1_700_000_000_000L));
    }

    @Test
    void readsTheOneRequestOfSingleRepositoryTaskAsItsRound() {
      when(stateService.task("ABC-1")).thenReturn(Optional.of(oneRepository));
      ReviewFacts facts =
          new ReviewFacts(
              new ReviewFacts.Request(true, true, false, false, 7),
              new ReviewFacts.Pipeline("success", "", ""),
              new ReviewFacts.Discussion(List.of("rename x"), List.of(), List.of(), 0));
      when(reviewReader.read(oneProject, "http://mr/1"))
          .thenReturn(new Answer<>(Optional.of(facts), TokenUsage.NONE));

      var read = reading.read("ABC-1");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Round.class,
              round -> {
                assertThat(round.mrUrl()).isEqualTo("http://mr/1");
                assertThat(round.facts()).isEqualTo(facts);
              });
    }
  }

  @Nested
  class ClosedRequests {
    @Test
    void refusesRoundWhoseRequestTheHostSaysDoesNotExist() {
      when(stateService.task("ABC-1")).thenReturn(Optional.of(oneRepository));
      when(reviewReader.read(oneProject, "http://mr/1"))
          .thenReturn(reviewAnswer().withExists(false).withStatus("").build());

      var read = reading.read("ABC-1");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Refused.class,
              refused -> {
                assertThat(refused.result().kind())
                    .isEqualTo(ReviewSweepService.SweepResult.Kind.GONE);
                assertThat(refused.result().message())
                    .isEqualTo("error: no such request: http://mr/1 (the host says so)");
              });
    }

    @Test
    void callsRequestClosedOnTheHostGoneAndNamesIt() {
      when(stateService.task("ABC-1")).thenReturn(Optional.of(oneRepository));
      when(reviewReader.read(oneProject, "http://mr/1"))
          .thenReturn(reviewAnswer().withClosed(true).withStatus("none").build());

      var read = reading.read("ABC-1");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Refused.class,
              refused -> {
                assertThat(refused.result().kind())
                    .isEqualTo(ReviewSweepService.SweepResult.Kind.GONE);
                assertThat(refused.request()).isEqualTo("http://mr/1");
              });
    }

    @Test
    void judgesTheRemainingRepositoriesWhereOneRequestWasClosedAndLeftTheTask() {
      when(stateService.task("ABC-42")).thenReturn(Optional.of(bothRepos));
      when(reviewReader.read(new TaskProject("ABC-42", "api"), "http://mr/api"))
          .thenReturn(reviewAnswer().withApproved(true).build());
      when(reviewReader.read(new TaskProject("ABC-42", "web"), "http://mr/web"))
          .thenReturn(reviewAnswer().withClosed(true).withStatus("none").build());
      when(mergedRequests.hostSaidClosed("ABC-42", web)).thenReturn(true);

      var read = reading.read("ABC-42");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Round.class,
              round -> {
                assertThat(round.task().project()).isEqualTo("api");
                assertThat(round.mrUrl()).isEqualTo("http://mr/api");
                assertThat(round.facts().request().approved()).isTrue();
              });
    }

    @Test
    void callsRequestTheHostSaysDoesNotExistGoneWhateverElseTheTaskHolds() {
      when(stateService.task("ABC-42")).thenReturn(Optional.of(bothRepos));
      when(reviewReader.read(new TaskProject("ABC-42", "api"), "http://mr/api"))
          .thenReturn(reviewAnswer().withExists(false).withStatus("").build());

      var read = reading.read("ABC-42");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Refused.class,
              refused ->
                  assertThat(refused.result().kind())
                      .isEqualTo(ReviewSweepService.SweepResult.Kind.GONE));
      verify(mergedRequests, never()).hostSaidClosed(any(), any());
    }

    @Test
    void refusesRoundWithNoRequestLeftWhereTheClosedOnesWereTheOnlyRequestsAndAnotherRepoHasNone() {
      when(stateService.task("ABC-42"))
          .thenReturn(
              Optional.of(
                  TaskStateBuilder.of(null, null, TaskStatus.CI_POLLING)
                      .repos(List.of(api, new TaskRepo("docs", "/docs-wt", null, null)))
                      .ticket(tb -> tb.alias("a1"))
                      .build()));
      when(reviewReader.read(new TaskProject("ABC-42", "api"), "http://mr/api"))
          .thenReturn(reviewAnswer().withClosed(true).withStatus("none").build());
      when(mergedRequests.hostSaidClosed("ABC-42", api)).thenReturn(true);

      var read = reading.read("ABC-42");

      assertThat(read)
          .isInstanceOfSatisfying(
              RoundReading.Refused.class,
              refused ->
                  assertThat(refused.result().kind())
                      .isEqualTo(ReviewSweepService.SweepResult.Kind.NO_MR));
    }
  }
}
