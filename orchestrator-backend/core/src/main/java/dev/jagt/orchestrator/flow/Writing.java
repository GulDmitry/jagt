package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import java.util.Objects;

/** One in-place write effect applied onto the task it lands on. */
final class Writing {

  private Writing() {}

  static TaskState apply(TaskState task, TaskEffect.Written effect) {
    return switch (effect) {
      case null -> throw new IllegalArgumentException("effect");
      case TaskEffect.Written.WritesStopRead stopRead ->
          task.withWork(w ->
              w.withStop(Objects.requireNonNull(task.work().stop()).withRead(stopRead.read())));
      case TaskEffect.Written.Tells tells ->
          task.withRound(
              r -> r.withTold(task.round().toldOrNone().with(tells.kind(), tells.key())));
      case TaskEffect.Written.TellsPoint tells ->
          task.withRound(
              r -> r.withTold(task.round().toldOrNone().withPoint(tells.pointId(), tells.key())));
      case TaskEffect.Written.Untells untells ->
          task.withRound(r ->
              r.withTold(
                  task.round()
                      .toldOrNone()
                      .without(untells.kinds().toArray(ToldOnce.Kind[]::new))));
      case TaskEffect.Written.CountsThreads counts ->
          task.withChecks(c -> c.withUnresolvedThreads(counts.unresolved()));
      case TaskEffect.Written.PutsHolderFirst _ ->
          task.toBuilder().repos(task.placement().holderFirst()).build();
      case TaskEffect.Written.NarrowsTrust narrows ->
          task.withGate(g ->
              g.withGitTrust(
                  Objects.requireNonNull(task.gate().gitTrust()).excluding(narrows.entries())));
    };
  }
}
