package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.stop.TaskStop;

public sealed interface Decision {

  record Stay() implements Decision {}

  /** A move the stored facts already call for, taken through the chart like any other; a tick. */
  record Land(ProgressStep step, TaskMove move) implements Decision {}

  /** The first red read of a step: its failed jobs run again and the step stays open. */
  record Rerun(ProgressStep step) implements Decision {}

  record Retry(ProgressStep step) implements Decision {}

  record Restart(ProgressStep step) implements Decision {}

  record Stop(ProgressStep step, TaskStop stop) implements Decision {}
}
