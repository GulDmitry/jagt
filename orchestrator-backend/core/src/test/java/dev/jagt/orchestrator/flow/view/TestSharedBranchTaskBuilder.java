package dev.jagt.orchestrator.flow.view;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.util.List;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestSharedBranchTaskBuilder(TaskStatus status, @Nullable String mrUrl) {

  public static TestSharedBranchTaskBuilder sharedBranchTask(TaskStatus status) {
    return new TestSharedBranchTaskBuilder(status, null);
  }

  public TaskState build() {
    return TaskStateBuilder.of("proj", "/wt", status)
        .mrUrl(mrUrl)
        .ticket(tb -> tb.alias("a1"))
        .work(wb ->
            wb.deployment(
                new Deployment(
                    1, List.of(Deployment.Target.of("proj", "dev").withMerge("abc1234")), 1, null)))
        .build();
  }
}
