package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import java.util.List;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/**
 * The one place a task's status, stop, plan gate, report, turn, deployment, session, git trust,
 * repository request, review requests, checks, approval and infrastructure re-runs are written: the
 * chart's step, every effect applied in order. Each family of moves is reached by its accessor. A
 * step breaking an invariant of the write is applied and told to {@code violated}, never thrown.
 */
public final class TaskReducer {

  private final Reduction engine;

  public TaskReducer(
      TaskChart chart,
      Consumer<Generation.Stale> dropped,
      Consumer<Unclassified> unclassified,
      Consumer<InvariantBreak> violated,
      Consumer<AppliedMove> applied) {
    engine = new Reduction(chart, new ReducerOutlets(dropped, unclassified, violated, applied));
  }

  /** {@code move} applied to {@code task}; where the chart has no edge for it the status stays. */
  TaskState reduce(
      TaskState task, TaskMove move, @Nullable String message, boolean event, long now) {
    List<TaskEffect> effects = engine.landing(task, move, now);
    return effects.isEmpty()
        ? stayed(task, message, event, now)
        : Reduction.applied(task, effects, message, event, now);
  }

  /** A line or a step written on the status the task already has, no move taken. */
  TaskState stayed(TaskState task, @Nullable String message, boolean event, long now) {
    return Reduction.stayed(task, message, event, now);
  }

  /** The moves of a task's stop, and the tick that lands the status its stored facts call for. */
  public StandingMoves standing() {
    return new StandingMoves(engine);
  }

  /** The moves of a headless role's claim. */
  public ClaimMoves claims() {
    return new ClaimMoves();
  }

  /** The moves of a task's plan gate, and what is told of it once. */
  public GateMoves gates() {
    return new GateMoves(engine);
  }

  /** What the stand-in left, took and sealed on a task. */
  public StandInMoves standIn() {
    return new StandInMoves(engine);
  }

  /** The moves of a task's deploy, its checkers and its infrastructure re-runs. */
  public DeployMoves deploys() {
    return new DeployMoves(engine);
  }

  /** The moves of a task's turn and session. */
  public TurnMoves turns() {
    return new TurnMoves(engine);
  }

  /** The moves of a task's git trust and repositories. */
  public RepoMoves repos() {
    return new RepoMoves(engine);
  }

  /** What jagt keeps on a task about its own work. */
  public BookkeepingMoves books() {
    return new BookkeepingMoves(engine);
  }

  /** What a read of the host said of a task's requests, checks and approval. */
  public HostMoves hosts() {
    return new HostMoves(engine);
  }
}
