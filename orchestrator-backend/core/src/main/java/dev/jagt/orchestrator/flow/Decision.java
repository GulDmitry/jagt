package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.Optional;

public sealed interface Decision {

  /**
   * {@code task} with the attempt a retry or a restart spends written on its step's beat, so a
   * restart of jagt does not spend it again; any other decision leaves it as it is.
   */
  default TaskState attemptedOn(TaskState task, long now) {
    Optional<ProgressStep> spending =
        switch (this) {
          case null -> throw new IllegalArgumentException("decision");
          case Retry retry -> Optional.of(retry.step());
          case Restart restart -> Optional.of(restart.step());
          case Stay _, Land _, Rerun _, Repeat _, Stop _ -> Optional.empty();
        };
    return spending
        .flatMap(step ->
            Optional.ofNullable(task.standing().beats().get(step.id()))
                .map(beat -> task.withStanding(s -> s.withBeat(step.id(), beat.attempted(now)))))
        .orElse(task);
  }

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
