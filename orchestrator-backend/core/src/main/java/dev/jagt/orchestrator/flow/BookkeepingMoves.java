package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.plan.PartRun;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.List;

/** The moves of what jagt keeps on a task about its own work: marks, refusals, spend and waits. */
public final class BookkeepingMoves {

  private final Reduction engine;

  BookkeepingMoves(Reduction engine) {
    this.engine = engine;
  }

  public TaskState marked(TaskState task, String step, String value) {
    return engine.step(task, new Bookkeeping.Marked(step, value));
  }

  public TaskState unmarked(TaskState task, String step) {
    return engine.step(task, new Bookkeeping.Unmarked(step));
  }

  public TaskState shipTreeKept(TaskState task, String digest) {
    return engine.step(task, new Bookkeeping.ShipTreeKept(digest));
  }

  public TaskState refused(TaskState task, RefusalKind kind, int times) {
    return engine.step(task, new Bookkeeping.Refused(kind, times));
  }

  public TaskState waitsNoted(TaskState task, Turn.Holder holder, boolean judged, long now) {
    return engine.step(task, new Bookkeeping.WaitsNoted(holder, judged, now));
  }

  public TaskState freshStartsSet(TaskState task, int count, long at) {
    return engine.step(task, new Bookkeeping.FreshStartsSet(count, at));
  }

  public TaskState partsSet(TaskState task, List<PartRun> parts) {
    return engine.step(task, new Bookkeeping.PartsSet(parts));
  }

  public TaskState stopOwed(TaskState task, TaskStop stop) {
    return engine.step(task, new Bookkeeping.StopOwed(stop));
  }

  /** The moves of what a task's sessions cost. */
  public SpendMoves spend() {
    return new SpendMoves(engine);
  }

  /** The instructions a task's session is given and told to read. */
  public InstructionMoves instructions() {
    return new InstructionMoves(engine);
  }
}
