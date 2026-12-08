package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.task.TaskState;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/** The machinery every move family shares: a move's effects from the chart, applied in order. */
final class Reduction {

  private static final long TIMELESS = 0;

  private final TaskChart chart;
  private final Consumer<Generation.Stale> dropped;
  private final Consumer<Unclassified> unclassified;

  Reduction(
      TaskChart chart, Consumer<Generation.Stale> dropped, Consumer<Unclassified> unclassified) {
    this.chart = chart;
    this.dropped = dropped;
    this.unclassified = unclassified;
  }

  TaskChart chart() {
    return chart;
  }

  /** A line or a step written on the status the task already has, no move taken. */
  static TaskState stayed(TaskState task, @Nullable String message, boolean event, long now) {
    return task.withStatus(task.standing().status(), message, event, now);
  }

  List<TaskEffect> effectsOf(TaskState task, TaskMove move) {
    Phases phases = Phases.of(task);
    List<String> gaps = chart.unclassified(phases, move);
    if (!gaps.isEmpty()) {
      Unclassified found = Unclassified.of(move, gaps);
      unclassified.accept(found);
      if (found.refused()) {
        throw Refusal.byState(
            found.kind()
                + " is refused: no class is declared for it at "
                + String.join(", ", gaps));
      }
    }
    return chart.effects(phases, move);
  }

  private List<TaskEffect> landing(TaskState task, TaskMove move) {
    return stale(task, move) ? List.of() : effectsOf(task, move);
  }

  private boolean stale(TaskState task, TaskMove move) {
    return move instanceof TaskMove.Observed read && movedPast(task, read.readAt());
  }

  boolean movedPast(TaskState task, Generation readAt) {
    Optional<Generation.Stale> stale =
        readAt.landingOn(task.ticket().alias(), Generation.of(readAt.kind(), task));
    stale.ifPresent(dropped);
    return stale.isPresent();
  }

  TaskState step(TaskState task, TaskMove move, long now) {
    return applied(task, landing(task, move), null, false, now);
  }

  TaskState step(TaskState task, TaskMove move) {
    List<TaskEffect> effects = landing(task, move);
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
