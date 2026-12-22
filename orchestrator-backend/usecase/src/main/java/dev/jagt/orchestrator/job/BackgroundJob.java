package dev.jagt.orchestrator.job;

import dev.jagt.orchestrator.task.TaskState;
import java.util.Map;

/** Work that runs with nobody watching and needs no task. */
public interface BackgroundJob extends ScheduledJob {

  /** A run never overlaps itself, but every job shares one pool. */
  void run();

  @Override
  default void runOn(Map<String, TaskState> tasks) {
    run();
  }
}
