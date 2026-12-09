package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.StepBeat;
import java.util.List;

/**
 * The session turn's beat as a write leaves it: an opened turn counts its deadline afresh and keeps
 * the attempts spent, so a retry's own turn does not undo it; a status landed, a working session or
 * a human's lift is an answer and spends none.
 */
final class SessionTurnBeat {

  private static final String STEP = new ProgressStep.SessionTurn().id();

  private SessionTurnBeat() {}

  static TaskState stamped(TaskState before, TaskState after, List<TaskEffect> effects, long now) {
    StepBeat last = before.standing().beats().get(STEP);
    String generation = Generation.of(Generation.Kind.SESSION_START, after).at();
    if (answered(after, effects)) {
      long since = last == null ? now : last.since();
      int reds = last == null ? 0 : last.reds();
      return after.withStanding(
          s -> s.withBeat(STEP, new StepBeat(since, now, 0, reds, generation)));
    }
    if (effects.stream().anyMatch(TaskEffect.OpensTurn.class::isInstance)) {
      int attempts = last == null ? 0 : last.attempts();
      int reds = last == null ? 0 : last.reds();
      return after.withStanding(
          s -> s.withBeat(STEP, new StepBeat(now, now, attempts, reds, generation)));
    }
    return after;
  }

  private static boolean answered(TaskState after, List<TaskEffect> effects) {
    return effects.stream()
        .anyMatch(effect ->
            switch (effect) {
              case TaskEffect.Lands _, TaskEffect.Lifts _, TaskEffect.ClearsStop _ -> true;
              case TaskEffect.Escalates _ -> true;
              case TaskEffect.Signs _ ->
                  SessionPhase.of(after.work().session()) == SessionPhase.WORKING;
              case null, default -> false;
            });
  }
}
