package dev.jagt.orchestrator.job.checker;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.util.List;

public record TestDeployedTaskBuilder() {

  public static TestDeployedTaskBuilder deployedTask() {
    return new TestDeployedTaskBuilder();
  }

  public TaskState build() {
    return TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
        .ticket(tb -> tb.alias("a1"))
        .build()
        .withWork(w ->
            w.withDeployment(
                new Deployment(
                    1,
                    List.of(Deployment.Target.of("proj", "dev").withMerge("0123456789abcdef")),
                    1,
                    "digest")));
  }
}
