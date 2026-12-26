package dev.jagt.orchestrator.job;

import dev.jagt.orchestrator.task.TaskState;
import java.util.Map;

/** Work that runs with nobody watching and needs no task. */
public interface BackgroundJob extends ScheduledJob {

  /** A run never overlaps itself, but every job shares one pool. */
  JobOutcome run();

  @Override
  default JobOutcome runOn(Map<String, TaskState> tasks) {
    return run();
  }
}
