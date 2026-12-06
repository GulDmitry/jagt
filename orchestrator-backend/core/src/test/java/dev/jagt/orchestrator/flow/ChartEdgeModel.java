package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskStatus;

record ChartEdgeModel(TaskStatus from, String label, TaskStatus to) {

  static final String ALL = "all";
  static final String ALWAYS = "always";
}
