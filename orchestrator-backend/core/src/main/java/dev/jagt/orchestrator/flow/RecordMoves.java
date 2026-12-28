package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.plan.Probe;
import dev.jagt.orchestrator.task.ticket.TrackerEvent;
import dev.jagt.orchestrator.task.ticket.TrackerPost;
import java.util.List;

/**
 * What jagt's own checks recorded on a task: verification probes, host polls, unread reads and
 * tracker posts.
 */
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

  public TaskState trackerPostKept(TaskState task, TrackerPost post) {
    return engine.step(task, new Bookkeeping.TrackerPostKept(post));
  }

  public TaskState trackerPostMoved(TaskState task, TrackerEvent event, TrackerPost.State state) {
    return engine.step(task, new Bookkeeping.TrackerPostMoved(event, state));
  }

  public TaskState withholdingSet(TaskState task, String action, boolean withheld) {
    return engine.step(task, new Bookkeeping.WithholdingSet(action, withheld));
  }

  public TaskState shelfSet(TaskState task, boolean on) {
    return engine.step(task, new Bookkeeping.ShelfSet(on));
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
