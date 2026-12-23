package dev.jagt.orchestrator.job.review;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.util.List;
import java.util.stream.IntStream;

public record TestUnattendedMovesTaskBuilder(long now, TaskState due) {

  public static TestUnattendedMovesTaskBuilder unattendedMovesTask(long now, TaskState due) {
    return new TestUnattendedMovesTaskBuilder(now, due);
  }

  public TaskState build() {
    List<StatusChange> moves =
        IntStream.range(0, 20)
            .mapToObj(i ->
                new StatusChange(TaskStatus.CI_POLLING, now - 1_000L - i, ActionOrigin.AUTO_REVIEW))
            .toList();
    return TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
        .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
        .standing(sb -> sb.history(moves))
        .round(rb ->
            rb.autoReview(true)
                .mrCreatedAt(due.round().mrCreatedAt())
                .lastPolledAt(due.round().lastPolledAt()))
        .build();
  }
}
