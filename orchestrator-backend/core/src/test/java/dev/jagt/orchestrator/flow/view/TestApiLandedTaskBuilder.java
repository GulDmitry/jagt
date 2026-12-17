package dev.jagt.orchestrator.flow.view;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;

public record TestApiLandedTaskBuilder(TaskStatus status) {

  public static TestApiLandedTaskBuilder apiLandedTask(TaskStatus status) {
    return new TestApiLandedTaskBuilder(status);
  }

  public TaskState build() {
    return TaskStateBuilder.of(null, null, status)
        .repos(List.of(TaskRepo.of("api", "/api-wt"), TaskRepo.of("web", "/web-wt")))
        .ticket(tb -> tb.alias("a1"))
        .work(wb ->
            wb.deployment(
                new Deployment(
                    1,
                    List.of(
                        Deployment.Target.of("api", "dev").withMerge("abc1234"),
                        Deployment.Target.of("web", "dev")),
                    1,
                    null)))
        .build();
  }
}
