package dev.jagt.orchestrator.service.round;

import static dev.jagt.orchestrator.service.TestReviewAnswerBuilder.reviewAnswer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.repo.MergedRequests;
import dev.jagt.orchestrator.service.repo.OwedRequests;
import dev.jagt.orchestrator.service.review.ReviewRound;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.HostId;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RoundReadingIdsTest {

  private final TaskState oneRepository =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
          .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
          .ticket(tb -> tb.alias("a1"))
          .build();
  private final TaskState bothRepos =
      TaskStateBuilder.of(null, null, TaskStatus.CI_POLLING)
          .repos(
              List.of(
                  new TaskRepo("api", "/wt", "git@host:g/api.git", "http://mr/api"),
                  new TaskRepo("web", "/web-wt", "git@host:g/web.git", "http://mr/web")))
          .ticket(tb -> tb.alias("a1"))
          .build();
  private final StateService stateService = mock(StateService.class);
  private final ReviewRound reviewReader = mock(ReviewRound.class);
  private final RoundReading reading =
      new RoundReading(
          stateService,
          reviewReader,
          mock(MergedRequests.class),
          mock(OwedRequests.class),
          new UnreadRounds(stateService, mock(StandingClaims.class)));
  private final RoundIds named =
      new RoundIds.Read(
          List.of(new RoundIds.OpenThread(new HostId("t1"), new HostId("n1"))),
          Optional.of(new HostId("c0ffee")),
          List.of(new HostId("job_1")));

  @BeforeEach
  void hostNamesEveryRound() {
    when(reviewReader.roundIds(any(), any(), any())).thenReturn(named);
  }

  @Test
  void refusesTheSweepAsUnreadableWhereTheHostsIdsAreUnread() {
    when(stateService.task("ABC-1")).thenReturn(Optional.of(oneRepository));
    when(reviewReader.read(new TaskProject("ABC-1", "proj"), "http://mr/1"))
        .thenReturn(reviewAnswer().build());
    when(reviewReader.roundIds(any(), any(), any()))
        .thenReturn(RoundIds.unread(Observation.Cause.CAPPED));

    var read = reading.read("ABC-1");

    assertThat(read)
        .isInstanceOfSatisfying(
            RoundReading.Refused.class,
            refused -> {
              assertThat(refused.result().kind())
                  .isEqualTo(ReviewSweepService.SweepResult.Kind.UNREADABLE);
              assertThat(refused.result().message()).contains("CAPPED", "reads again");
            });
    verify(stateService).reduce(eq("ABC-1"), any());
  }

  @Test
  void endsTheUnreadRunWhereTheRoundIsReadable() {
    when(stateService.task("ABC-1")).thenReturn(Optional.of(oneRepository));
    when(reviewReader.read(new TaskProject("ABC-1", "proj"), "http://mr/1"))
        .thenReturn(reviewAnswer().build());

    reading.read("ABC-1");

    verify(stateService).reduce(eq("ABC-1"), any());
  }

  @Test
  void carriesTheIdsTheHostNamedForTheOneRequest() {
    when(stateService.task("ABC-1")).thenReturn(Optional.of(oneRepository));
    when(reviewReader.read(new TaskProject("ABC-1", "proj"), "http://mr/1"))
        .thenReturn(reviewAnswer().build());

    var read = reading.read("ABC-1");

    assertThat(read)
        .isInstanceOfSatisfying(
            RoundReading.Round.class, round -> assertThat(round.ids()).isEqualTo(named));
  }

  @Test
  void tellsEachIdByItsProjectWhereSeveralRepositoriesAreOneRound() {
    when(stateService.task("ABC-1")).thenReturn(Optional.of(bothRepos));
    when(reviewReader.read(new TaskProject("ABC-1", "api"), "http://mr/api"))
        .thenReturn(reviewAnswer().build());
    when(reviewReader.read(new TaskProject("ABC-1", "web"), "http://mr/web"))
        .thenReturn(reviewAnswer().build());

    var read = reading.read("ABC-1");

    assertThat(read)
        .isInstanceOfSatisfying(
            RoundReading.Round.class,
            round ->
                assertThat(round.ids())
                    .isEqualTo(
                        new RoundIds.Read(
                            List.of(
                                new RoundIds.OpenThread(new HostId("api:t1"), new HostId("api:n1")),
                                new RoundIds.OpenThread(
                                    new HostId("web:t1"), new HostId("web:n1"))),
                            Optional.of(new HostId("api:c0ffee,web:c0ffee")),
                            List.of(new HostId("api:job_1"), new HostId("web:job_1")))));
  }
}
