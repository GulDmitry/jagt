package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.StepBeat;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * The deploy's beat as a recorded step leaves it: a press opens it, each later step and each read
 * that listed the pipelines of an open beat counts its deadline afresh, a re-run spends its red
 * read, a read that could not list a pipeline is no sign, and the green pipelines end it.
 */
final class DeployBeat {

  private static final String STEP = new ProgressStep.Deploy().id();

  private DeployBeat() {}

  static TaskState stepped(TaskState before, TaskState after, DeployStep step, long now) {
    return switch (step) {
      case null -> throw new IllegalArgumentException("step");
      case DeployStep.Opened _ -> beat(after, null, now, 0);
      case DeployStep.Green _ -> after.withStanding(s -> s.withoutBeat(STEP));
      case DeployStep.ReadOn read when read.unread() != null -> after;
      case DeployStep.Retried _ -> beat(after, last(after), now, 1);
      case DeployStep.ReadOn _ -> last(after) == null ? after : beat(after, last(after), now, 0);
      case DeployStep.Merged _,
          DeployStep.Fixed _,
          DeployStep.Conflicted _,
          DeployStep.RedDisproved _,
          DeployStep.Pushed _,
          DeployStep.Blocked _,
          DeployStep.Reverted _,
          DeployStep.Discarded _,
          DeployStep.Dropped _,
          DeployStep.Asked _,
          DeployStep.Bare _,
          DeployStep.RedRead _,
          DeployStep.Seen _,
          DeployStep.Referred _,
          DeployStep.Told _,
          DeployStep.Held _,
          DeployStep.Cleared _ ->
          Objects.equals(before.work().deployment(), after.work().deployment())
              ? after
              : beat(after, last(after), now, 0);
    };
  }

  private static @Nullable StepBeat last(TaskState task) {
    return task.standing().beats().get(STEP);
  }

  private static TaskState beat(TaskState task, @Nullable StepBeat last, long now, int reds) {
    long since = last == null ? now : last.since();
    int attempts = last == null ? 0 : last.attempts();
    int spent = last == null ? reds : last.reds() + reds;
    String generation = Generation.of(Generation.Kind.DEPLOY_COMMIT, task).at();
    return task.withStanding(
        s -> s.withBeat(STEP, new StepBeat(since, now, attempts, spent, generation)));
  }
}
