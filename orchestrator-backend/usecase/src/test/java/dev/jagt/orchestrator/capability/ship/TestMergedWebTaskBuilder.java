package dev.jagt.orchestrator.capability.ship;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;

public record TestMergedWebTaskBuilder() {

  public static TestMergedWebTaskBuilder mergedWebTask() {
    return new TestMergedWebTaskBuilder();
  }

  public TaskState build() {
    return TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED)
        .repos(
            List.of(
                new TaskRepo("demo", "/wt", null, "http://mr/1"),
                new TaskRepo("web", "/wt-web", null, "http://mr/2").withMergedByHost()))
        .ticket(tb -> tb.title("t"))
        .build();
  }
}
