package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.plan.Probe;
import java.util.List;

/** What jagt's own checks recorded on a task: verification probes, host polls and unread reads. */
public final class RecordMoves {

  private final Reduction engine;

  RecordMoves(Reduction engine) {
    this.engine = engine;
  }

  public TaskState probesRecorded(TaskState task, List<Probe> probes) {
    return engine.step(task, new Bookkeeping.ProbesRecorded(probes));
  }

  public TaskState unverifiedAdded(TaskState task, List<String> names) {
    return engine.step(task, new Bookkeeping.UnverifiedAdded(names));
  }

  public TaskState polledAt(TaskState task, long at) {
    return engine.step(task, new Bookkeeping.PolledAt(at));
  }

  public TaskState unreadNoted(TaskState task, Observation.Cause cause) {
    return engine.step(task, new Bookkeeping.UnreadNoted(cause));
  }

  public TaskState unreadCleared(TaskState task) {
    return engine.step(task, new Bookkeeping.UnreadCleared());
  }
}
