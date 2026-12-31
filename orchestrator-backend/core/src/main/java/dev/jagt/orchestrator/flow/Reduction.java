package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.task.TaskState;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** The machinery every move family shares: a move's effects from the chart, applied in order. */
final class Reduction {

  private static final long TIMELESS = 0;

  private final TaskChart chart;
  private final ReducerOutlets watch;

  Reduction(TaskChart chart, ReducerOutlets watch) {
    this.chart = chart;
    this.watch = watch;
  }

  TaskChart chart() {
    return chart;
  }

  /** A line or a step written on the status the task already has, no move taken. */
  static TaskState stayed(TaskState task, @Nullable String message, boolean event, long now) {
    return task.withStatus(task.standing().status(), message, event, now);
  }

  /** The effects of {@code move}, told to {@code applied} where there are any. */
  List<TaskEffect> landing(TaskState task, TaskMove move, long now) {
    List<TaskEffect> effects = effectsOf(task, move);
    if (!effects.isEmpty()) {
      watch.applied().accept(new AppliedMove(task.ticket().alias(), move, now));
    }
    return effects;
  }

  private List<TaskEffect> effectsOf(TaskState task, TaskMove move) {
    if (move instanceof Bookkeeping bookkeeping) {
      return List.of(new TaskEffect.Written.Books(bookkeeping));
    }
    Phases phases = Phases.of(task);
    List<String> gaps = chart.unclassified(phases, move);
    if (!gaps.isEmpty()) {
      Unclassified found = Unclassified.of(move, gaps);
      watch.unclassified().accept(found);
      if (found.refused()) {
        throw Refusal.byState(
            found.kind()
                + " is refused: no class is declared for it at "
                + String.join(", ", gaps));
      }
    }
    List<TaskEffect> effects = chart.effects(phases, move);
    WriteDoorInvariants.broken(task, move, effects).forEach(watch.violated());
    return effects;
  }

  private boolean stale(TaskState task, TaskMove move) {
    return move instanceof TaskMove.Observed read && movedPast(task, read.readAt());
  }

  boolean movedPast(TaskState task, Generation readAt) {
    Optional<Generation.Stale> stale =
        readAt.landingOn(task.ticket().alias(), Generation.of(readAt.kind(), task));
    stale.ifPresent(watch.dropped());
    return stale.isPresent();
  }

  /** {@code task} as {@code move} would leave it, nothing journalled and nothing watched. */
  TaskState foreseen(TaskState task, TaskMove move, long now) {
    return applied(task, chart.effects(Phases.of(task), move), null, false, now);
  }

  TaskState step(TaskState task, TaskMove move, long now) {
    return applied(
        task, stale(task, move) ? List.of() : landing(task, move, now), null, false, now);
  }

  TaskState step(TaskState task, TaskMove move) {
    List<TaskEffect> effects = stale(task, move) ? List.of() : landing(task, move, TIMELESS);
    effects.stream()
        .filter(TaskEffect::readsTime)
        .findFirst()
        .ifPresent(effect -> {
          throw new IllegalStateException(
              "a move sent without a time yields " + effect.getClass().getSimpleName());
        });
    return applied(task, effects, null, false, TIMELESS);
  }

  static TaskState applied(
      TaskState task, List<TaskEffect> effects, @Nullable String message, boolean event, long now) {
    TaskState moved = task;
    for (TaskEffect effect : effects) {
      moved = Applying.apply(moved, effect, message, event, now);
    }
    return now == TIMELESS
        ? moved
        : HostReadBeat.stamped(SessionTurnBeat.stamped(task, moved, effects, now), effects, now);
  }
}
