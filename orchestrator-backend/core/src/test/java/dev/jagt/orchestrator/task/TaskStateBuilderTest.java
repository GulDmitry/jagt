package dev.jagt.orchestrator.task;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.util.List;
import org.junit.jupiter.api.Test;

class TaskStateBuilderTest {

  @Test
  void startsOnTheGivenStatusInTheGivenRepositoryWhenNothingElseIsSet() {
    TaskState built = TaskStateBuilder.of("sc", "/wt", TaskStatus.NEW).build();

    assertThat(built.standing().status()).isEqualTo(TaskStatus.NEW);
    assertThat(built.repos()).containsExactly(TaskRepo.of("sc", "/wt"));
  }

  @Test
  void keepsEverySubRecordFieldItWasGiven() {
    TaskState built =
        TaskStateBuilder.of("sc", "/wt", TaskStatus.NEW)
            .mrUrl("https://mr/1")
            .standing(standing -> standing.lastActiveAt(7L).message("hello"))
            .ticket(ticket ->
                ticket
                    .alias("a1")
                    .title("A title")
                    .ticketUrl("https://t/ABC-42")
                    .baseBranch("release")
                    .openedBy(ActionOrigin.BOARD))
            .round(round -> round.requestOpenedAt(5L).autoReview(true))
            .checks(checks -> checks.pipelineUrl("https://ci/1").unverified(List.of("lint")))
            .gate(gate -> gate.planApproved(true))
            .work(work -> work.repoRequest("other"))
            .build();

    assertThat(built.repos().get(0).mrUrl()).isEqualTo("https://mr/1");
    assertThat(built.standing().lastActiveAt()).isEqualTo(7L);
    assertThat(built.standing().message()).isEqualTo("hello");
    assertThat(built.ticket().alias()).isEqualTo("a1");
    assertThat(built.ticket().title()).isEqualTo("A title");
    assertThat(built.ticket().ticketUrl()).isEqualTo("https://t/ABC-42");
    assertThat(built.ticket().baseBranch()).isEqualTo("release");
    assertThat(built.ticket().openedBy()).isEqualTo(ActionOrigin.BOARD);
    assertThat(built.round().requestOpenedAt()).isEqualTo(5L);
    assertThat(built.round().autoReview()).isTrue();
    assertThat(built.checks().pipelineUrl()).isEqualTo("https://ci/1");
    assertThat(built.checks().unverified()).containsExactly("lint");
    assertThat(built.gate().planApproved()).isTrue();
    assertThat(built.work().repoRequest()).isEqualTo("other");
  }

  @Test
  void replacesTheRepositoriesWhenReposAreGiven() {
    List<TaskRepo> repos = List.of(TaskRepo.of("sc", "/a"), TaskRepo.of("api", "/b"));

    TaskState built = TaskStateBuilder.of(null, null, TaskStatus.IN_PROGRESS).repos(repos).build();

    assertThat(built.repos()).containsExactlyElementsOf(repos);
  }
}
