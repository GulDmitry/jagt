package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.util.List;

public record TestDeployedTargetsTaskBuilder(List<Deployment.Target> targets) {

  public static TestDeployedTargetsTaskBuilder deployedTask(Deployment.Target... targets) {
    return new TestDeployedTargetsTaskBuilder(List.of(targets));
  }

  public TaskState build() {
    return TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
        .work(wb -> wb.deployment(Deployment.defaults().withTargets(targets)))
        .build();
  }
}
