package dev.jagt.orchestrator.job;

import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.task.TaskState;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** A job that acts on one task at a time, and only on the tasks its {@link #watch()} admits. */
public interface TaskJob extends ScheduledJob {

  Watch watch();

  JobOutcome run(String taskId, TaskState task);

  /**
   * Hands {@link #run(String, TaskState)} each of {@code tasks} the watch admits, in the map's
   * order; the run says the first fault of its tasks, else the first gone.
   */
  @Override
  default JobOutcome runOn(Map<String, TaskState> tasks) {
    Watch watch = watch();
    List<JobOutcome> outcomes = new ArrayList<>();
    tasks.forEach((taskId, task) -> {
      if (watch.admits(task)) {
        outcomes.add(run(taskId, task));
      }
    });
    return JobOutcome.settled(outcomes);
  }
}
