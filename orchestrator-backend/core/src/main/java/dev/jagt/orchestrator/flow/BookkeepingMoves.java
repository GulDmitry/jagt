package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.plan.Probe;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;

/** The moves of what jagt keeps on a task about its own work: marks, refusals, spend and waits. */
public final class BookkeepingMoves {

  private final Reduction engine;

  BookkeepingMoves(Reduction engine) {
    this.engine = engine;
  }

  public TaskState marked(TaskState task, String step, String value) {
    return engine.step(task, new TaskMove.Marked(step, value));
  }

  public TaskState unmarked(TaskState task, String step) {
    return engine.step(task, new TaskMove.Unmarked(step));
  }

  public TaskState shipTreeKept(TaskState task, String digest) {
    return engine.step(task, new TaskMove.ShipTreeKept(digest));
  }

  public TaskState refused(TaskState task, RefusalKind kind, int times) {
    return engine.step(task, new TaskMove.Refused(kind, times));
  }

  public TaskState usageCharged(TaskState task, TokenUsage usage) {
    return engine.step(task, new TaskMove.UsageCharged(usage));
  }

  /** {@code usage} counted for {@code log} where its mark still stands at {@code from}. */
  public TaskState spendCounted(
      TaskState task, String log, long from, TokenUsage usage, long mark) {
    return engine.step(task, new TaskMove.SpendCounted(log, from, usage, mark));
  }

  public TaskState waitsNoted(TaskState task, Turn.Holder holder, boolean judged, long now) {
    return engine.step(task, new TaskMove.WaitsNoted(holder, judged, now));
  }

  public TaskState unreadNoted(TaskState task, Observation.Cause cause) {
    return engine.step(task, new TaskMove.UnreadNoted(cause));
  }

  public TaskState unreadCleared(TaskState task) {
    return engine.step(task, new TaskMove.UnreadCleared());
  }

  public TaskState freshStartsSet(TaskState task, int count, long at) {
    return engine.step(task, new TaskMove.FreshStartsSet(count, at));
  }

  public TaskState stopOwed(TaskState task, TaskStop stop) {
    return engine.step(task, new TaskMove.StopOwed(stop));
  }

  public TaskState baseBranchSet(TaskState task, String branch) {
    return engine.step(task, new TaskMove.BaseBranchSet(branch));
  }

  public TaskState probesRecorded(TaskState task, List<Probe> probes) {
    return engine.step(task, new TaskMove.ProbesRecorded(probes));
  }

  public TaskState unverifiedAdded(TaskState task, List<String> names) {
    return engine.step(task, new TaskMove.UnverifiedAdded(names));
  }

  public TaskState polledAt(TaskState task, long at) {
    return engine.step(task, new TaskMove.PolledAt(at));
  }
}
