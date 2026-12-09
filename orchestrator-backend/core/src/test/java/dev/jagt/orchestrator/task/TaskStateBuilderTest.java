package dev.jagt.orchestrator.task;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.util.List;
import org.junit.jupiter.api.Test;

class TaskStateBuilderTest {

  @Test
  void buildsTheSameTaskAsTheFlatBuilderWhenNothingIsSet() {
    TaskState flat = TaskState.builder("sc", "/wt", TaskStatus.NEW).build();

    TaskState built = TaskStateBuilder.of("sc", "/wt", TaskStatus.NEW).build();

    assertThat(built).isEqualTo(flat);
  }

  @Test
  void buildsTheSameTaskAsTheFlatBuilderWhenEverySubRecordIsSet() {
    TaskState flat =
        TaskState.builder("sc", "/wt", TaskStatus.NEW)
            .lastActiveAt(7L)
            .message("hello")
            .alias("a1")
            .title("A title")
            .ticketUrl("https://t/ABC-42")
            .baseBranch("release")
            .openedBy(ActionOrigin.BOARD)
            .requestOpenedAt(5L)
            .autoReview(true)
            .pipelineUrl("https://ci/1")
            .unverified(List.of("lint"))
            .planApproved(true)
            .repoRequest("other")
            .mrUrl("https://mr/1")
            .build();

    TaskState built =
        TaskStateBuilder.of("sc", "/wt", TaskStatus.NEW)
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
            .mrUrl("https://mr/1")
            .build();

    assertThat(built).isEqualTo(flat);
  }

  @Test
  void buildsTheSameTaskAsTheFlatBuilderWhenReposAreGiven() {
    List<TaskRepo> repos = List.of(TaskRepo.of("sc", "/a"), TaskRepo.of("api", "/b"));
    TaskState flat = TaskState.builder(repos, TaskStatus.IN_PROGRESS).build();

    TaskState built = TaskStateBuilder.of(null, null, TaskStatus.IN_PROGRESS).repos(repos).build();

    assertThat(built).isEqualTo(flat);
  }
}
