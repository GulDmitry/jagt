package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.task.TaskState;

/** The reach the configuration gives a task: the one place the deploy gate's facts are built. */
@FunctionalInterface
public interface ConfiguredReach {

  Facts.Reach of(TaskState task);
}
