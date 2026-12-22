package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.stop.TaskStop;

public sealed interface Decision {

  record Stay() implements Decision {}

  /** A move the stored facts already call for, taken through the chart like any other. */
  record Land(ProgressStep step, TaskMove move) implements Decision {}

  /** A red read of a step: its failed jobs run again and the step stays open. */
  record Rerun(ProgressStep step) implements Decision {}

  /**
   * A step's failure repeats one already relayed: the task stops, its step's effect naming the
   * stop.
   */
  record Repeat(ProgressStep step) implements Decision {}

  record Retry(ProgressStep step) implements Decision {}

  record Restart(ProgressStep step) implements Decision {}

  record Stop(ProgressStep step, TaskStop stop) implements Decision {

    /**
     * True where another writer owed the stop: it rides the judge round's step, whose own policy
     * ends by a move, so its policy never earned it.
     */
    public boolean owed() {
      return step instanceof ProgressStep.JudgeRound;
    }
  }
}
