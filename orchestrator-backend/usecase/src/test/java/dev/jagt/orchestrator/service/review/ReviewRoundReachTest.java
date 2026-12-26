package dev.jagt.orchestrator.service.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.assistant.ReviewReader;
import dev.jagt.orchestrator.service.reach.ReachHold;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReviewRoundReachTest {

  private final ReviewRoundWorldModel world = ReviewRoundWorldModel.of();
  private final ReviewReader reader = world.reader();
  private final CodeHost host = world.host();
  private final ReachHold hold = new ReachHold(world.ledger());
  private final ReviewRound round = world.round();
  private final TaskProject taskProject = new TaskProject("ABC-1", "proj");
  private final TaskState task =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED)
          .repos(List.of(new TaskRepo("proj", "/wt", "https://mr/team/app.git", null)))
          .build();
  private final Answer<ReviewFacts> rejected =
      Answer.failed(TokenUsage.NONE, "HTTP 401 Unauthorized");
  private final Answer<ReviewFacts> quietRound = world.quietRound();

  @Test
  void holdsTheTaskOnTheReachOnTheFirstReadRefusedForItsCredential() {
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(new Reading.Gone<>());
    when(reader.read("ABC-1", "http://mr/1")).thenReturn(rejected);

    round.read(taskProject, "http://mr/1");

    assertThat(hold.waitingOn(task)).contains("review read at mr");
  }

  @Test
  void holdsNothingWhereTheReadFailedForAnotherCause() {
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(new Reading.Gone<>());
    when(reader.read("ABC-1", "http://mr/1"))
        .thenReturn(Answer.failed(TokenUsage.NONE, "timed out"));

    round.read(taskProject, "http://mr/1");

    assertThat(hold.waitingOn(task)).isNull();
  }

  @Test
  void releasesTheTaskOnTheNextReadThatSucceeds() {
    when(host.requestFingerprint("proj", "http://mr/1")).thenReturn(new Reading.Gone<>());
    when(reader.read("ABC-1", "http://mr/1")).thenReturn(rejected).thenReturn(quietRound);

    round.read(taskProject, "http://mr/1");
    assertThat(hold.waitingOn(task)).isNotNull();
    round.read(taskProject, "http://mr/1");

    assertThat(hold.waitingOn(task)).isNull();
  }
}
