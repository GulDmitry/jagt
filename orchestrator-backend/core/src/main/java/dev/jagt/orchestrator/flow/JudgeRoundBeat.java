package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.Standing;
import dev.jagt.orchestrator.task.turn.StepBeat;
import java.time.Clock;
import org.jspecify.annotations.Nullable;

/**
 * The judge round's beat: a claim a headless role wrote, open until the session answers it by
 * moving the task or closing the turn it opened.
 */
final class JudgeRoundBeat {

  static final String STEP = new ProgressStep.JudgeRound().id();

  private JudgeRoundBeat() {}

  static TaskState claimed(TaskState task, long now) {
    return task.withStanding(s -> s.withBeat(STEP, new StepBeat(now, now, 0, 0, generation(task))));
  }

  static TaskState stamped(TaskState claimed, TaskState read, Clock clock) {
    if (claimed.work().turnOrNone().digest().isEmpty()) {
      return claimed;
    }
    Standing.PendingClaim open =
        new Standing.PendingClaim(
            Standing.PendingClaim.Saved.of(read),
            Standing.PendingClaim.Saved.of(claimed),
            claimed.work().turnOrNone());
    return claimed(claimed.withStanding(s -> s.withClaim(open)), clock.millis());
  }

  static TaskState reclaimed(TaskState task, @Nullable StepBeat before, long now) {
    long since = before == null ? now : before.since();
    int attempts = before == null ? 0 : before.attempts();
    return task.withStanding(
        s -> s.withBeat(STEP, new StepBeat(since, now, attempts, 0, generation(task))));
  }

  static @Nullable StepBeat current(TaskState task, @Nullable StepBeat stored) {
    Standing.PendingClaim claim = task.standing().claim();
    if (claim == null || stored == null || !claim.turn().sameTurnAs(task.work().turnOrNone())) {
      return null;
    }
    return claim.after().status() == task.standing().status()
            && stored.generation().equals(generation(task))
        ? stored
        : null;
  }

  static TaskState cleared(TaskState task) {
    return task.standing().claim() == null
        ? task
        : task.withStanding(s -> s.withClaim(null).withoutBeat(STEP));
  }

  private static String generation(TaskState task) {
    return String.valueOf(task.standing().statusSince());
  }
}
