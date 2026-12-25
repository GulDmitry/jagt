package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.usage.TokenUsage;

/** The moves of what a task's sessions cost. */
public final class SpendMoves {

  private final Reduction engine;

  SpendMoves(Reduction engine) {
    this.engine = engine;
  }

  public TaskState usageCharged(TaskState task, TokenUsage usage) {
    return engine.step(task, new Bookkeeping.UsageCharged(usage));
  }

  /** {@code usage} counted for {@code log} where its mark still stands at {@code from}. */
  public TaskState spendCounted(
      TaskState task, String log, long from, TokenUsage usage, long mark) {
    return engine.step(task, new Bookkeeping.SpendCounted(log, from, usage, mark));
  }
}
