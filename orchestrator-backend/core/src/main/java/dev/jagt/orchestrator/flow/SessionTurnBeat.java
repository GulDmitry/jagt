package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.session.Liveness;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.StepBeat;
import java.util.List;

/**
 * The session turn's beat as a write leaves it: an opened turn counts its deadline afresh and keeps
 * the attempts spent, so a retry's own turn does not undo it. A report leaving the status where it
 * stood, or a working session, counts the deadline again and keeps them too, so answering the
 * silence alone never earns the chain back; a status moved or a stop ended spends none.
 */
final class SessionTurnBeat {

  private static final String STEP = new ProgressStep.SessionTurn().id();

  private SessionTurnBeat() {}

  static TaskState stamped(TaskState before, TaskState after, List<TaskEffect> effects, long now) {
    StepBeat last = before.standing().beats().get(STEP);
    String generation = Generation.of(Generation.Kind.SESSION_START, after).at();
    int attempts = last == null ? 0 : last.attempts();
    int reds = last == null ? 0 : last.reds();
    long since = last == null ? now : last.since();
    if (movedOn(before, after, effects)) {
      return after.withStanding(
          s -> s.withBeat(STEP, new StepBeat(since, now, 0, reds, generation)));
    }
    if (answered(after, effects)) {
      return after.withStanding(
          s -> s.withBeat(STEP, new StepBeat(since, now, attempts, reds, generation)));
    }
    if (effects.stream().anyMatch(TaskEffect.OpensTurn.class::isInstance)) {
      return after.withStanding(
          s -> s.withBeat(STEP, new StepBeat(now, now, attempts, reds, generation)));
    }
    return after;
  }

  private static boolean movedOn(TaskState before, TaskState after, List<TaskEffect> effects) {
    boolean statusMoved = before.standing().status() != after.standing().status();
    return effects.stream()
        .anyMatch(
            effect -> endsTheStop(effect) || (statusMoved && effect instanceof TaskEffect.Lands));
  }

  private static boolean answered(TaskState after, List<TaskEffect> effects) {
    boolean working = Liveness.working(after.work().session());
    return effects.stream()
        .anyMatch(effect ->
            effect instanceof TaskEffect.Lands || (working && effect instanceof TaskEffect.Signs));
  }

  private static boolean endsTheStop(TaskEffect effect) {
    return effect instanceof TaskEffect.Lifts
        || effect instanceof TaskEffect.ClearsStop
        || effect instanceof TaskEffect.Escalates;
  }
}
