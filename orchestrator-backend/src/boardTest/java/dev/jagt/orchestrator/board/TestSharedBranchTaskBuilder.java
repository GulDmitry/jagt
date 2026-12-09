package dev.jagt.orchestrator.board;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.util.List;

public record TestSharedBranchTaskBuilder(TaskStateBuilder task) {

  public static TestSharedBranchTaskBuilder onSharedBranch(TaskStateBuilder task) {
    return new TestSharedBranchTaskBuilder(task);
  }

  public TaskState build() {
    return task.work(wb ->
            wb.deployment(
                new Deployment(
                    1, List.of(Deployment.Target.of("shop", "dev").withMerge("abc1234")), 1, null)))
        .build();
  }
}
