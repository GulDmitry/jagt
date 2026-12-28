package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.StepBeat;
import org.jspecify.annotations.Nullable;

/**
 * The verification's beat is the start of its latest run at the status it stands in: a run counts
 * its deadline afresh and keeps the attempts spent, and a failure repeating one already relayed is
 * its red read. A beat of an earlier stay at the status is not read.
 */
public final class VerificationBeat {

  private static final String STEP = new ProgressStep.Verifying().id();

  private VerificationBeat() {}

  /** {@code task} whose verification run starts at {@code now}: its deadline counts afresh. */
  public static TaskState started(TaskState task, long now) {
    StepBeat last = current(task, task.standing().beats().get(STEP));
    String generation = generation(task);
    return task.withStanding(s ->
        s.withBeat(
            STEP,
            last == null
                ? new StepBeat(now, now, 0, 0, generation)
                : new StepBeat(last.since(), now, last.attempts(), last.reds(), generation)));
  }

  /** {@code task} whose verification failed again on the tree it already failed on. */
  public static TaskState repeated(TaskState task) {
    StepBeat last = current(task, task.standing().beats().get(STEP));
    return last == null
        ? task
        : task.withStanding(s ->
            s.withBeat(
                STEP,
                new StepBeat(
                    last.since(),
                    last.lastAt(),
                    last.attempts(),
                    last.reds() + 1,
                    last.generation())));
  }

  /** Whether a failure repeating one already relayed was read at this stay at the status. */
  public static boolean failedAgain(TaskState task) {
    StepBeat last = current(task, task.standing().beats().get(STEP));
    return last != null && last.reds() > 0;
  }

  /** {@code task} whose verification reads start afresh, a lift having ended the stop they set. */
  public static TaskState cleared(TaskState task) {
    return task.withStanding(s -> s.withoutBeat(STEP));
  }

  static @Nullable StepBeat current(TaskState task, @Nullable StepBeat stored) {
    return stored != null && stored.generation().equals(generation(task)) ? stored : null;
  }

  private static String generation(TaskState task) {
    return String.valueOf(task.standing().statusSince());
  }
}
