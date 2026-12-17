package dev.jagt.orchestrator.triageeval;

import dev.jagt.orchestrator.eval.StopTriageCase;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.nio.file.Path;

public record TestStoppedTaskBuilder() {

  public static TestStoppedTaskBuilder stoppedTask() {
    return new TestStoppedTaskBuilder();
  }

  public TaskState build(Path worktree, int round, StopTriageCase stopped) {
    return TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.IN_PROGRESS)
        .ticket(tb -> tb.alias("t" + round))
        .build()
        .withWork(w -> w.withStop(new TaskStop(stopped.trigger(), 0L, stopped.evidence())));
  }
}
