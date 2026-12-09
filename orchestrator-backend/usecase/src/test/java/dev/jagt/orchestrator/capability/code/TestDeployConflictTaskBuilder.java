package dev.jagt.orchestrator.capability.code;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.nio.file.Path;
import java.util.List;

public record TestDeployConflictTaskBuilder(Path root, Deployment.Target target) {

  public static TestDeployConflictTaskBuilder deployConflictTask(
      Path root, Deployment.Target target) {
    return new TestDeployConflictTaskBuilder(root, target);
  }

  public TaskState build() {
    return TaskStateBuilder.of(
            "proj", root.resolve("ABC-1-demo").toString(), TaskStatus.DEPLOY_CONFLICT)
        .work(wb -> wb.deployment(new Deployment(1, List.of(target), 0, null)))
        .build();
  }
}
