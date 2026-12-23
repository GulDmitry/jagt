package dev.jagt.orchestrator.job;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestYourMoveTaskBuilder(
    String worktree,
    TaskStatus status,
    @Nullable String message,
    AgentReport report,
    @Nullable String mrUrl,
    @Nullable String repoRequest,
    @Nullable String pipelineStatus) {

  public static TestYourMoveTaskBuilder yourMoveTask() {
    return new TestYourMoveTaskBuilder(
        "/wt", TaskStatus.IN_PROGRESS, null, AgentReport.PLAIN, null, null, null);
  }

  public TaskState build() {
    return TaskStateBuilder.of("proj", worktree, status)
        .repos(List.of(TaskRepo.of("proj", worktree).withMrUrl(mrUrl)))
        .standing(sb -> sb.message(message).report(report))
        .ticket(tb -> tb.alias("a1"))
        .work(wb -> wb.repoRequest(repoRequest))
        .build()
        .withChecks(c -> c.toBuilder().pipelineStatus(pipelineStatus).build());
  }
}
