package dev.jagt.orchestrator.notify.delivery;

import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.notify.point.PointCatalogue.Standing;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import dev.jagt.orchestrator.task.turn.ToldOnce.Due;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** Writes a delivery as due and as settled, in the task's own state, so a restart finds it. */
@Component
public class DeliveryLedger {

  private final StateService state;
  private final Clock clock;

  public DeliveryLedger(StateService state, Clock clock) {
    this.state = state;
    this.clock = clock;
  }

  /**
   * Records {@code standing} due for each of {@code channels} it is not yet on record for, and as
   * told when {@code complete}, in one write. Returns the deliveries newly due.
   */
  List<Due> admit(String taskId, Standing standing, List<String> channels, boolean complete) {
    List<Due> fresh = new ArrayList<>();
    state.reduce(
        taskId,
        (reducer, current) -> recorded(reducer, current, standing, channels, complete, fresh));
    return List.copyOf(fresh);
  }

  private TaskState recorded(
      TaskReducer reducer,
      TaskState current,
      Standing standing,
      List<String> channels,
      boolean complete,
      List<Due> fresh) {
    String id = standing.point().id();
    String key = standing.key();
    long now = clock.millis();
    ToldOnce told = current.round().toldOrNone();
    TaskState next = current;
    for (String channel : channels) {
      if (!told.recorded(id, channel, key)) {
        next = reducer.gates().deliveries().due(next, id, channel, key, now);
        fresh.add(new Due(id, channel, key, now));
      }
    }
    if (complete && !told.saidPoint(id, key)) {
      next = reducer.gates().told(next, standing.point(), key);
    }
    return next;
  }

  /** Records {@code standing} as told to nobody: what stands at the first read is not told. */
  public void told(String taskId, Standing standing) {
    admit(taskId, standing, List.of(), true);
  }

  void settle(DeliveryRef ref) {
    state.reduce(
        ref.taskId(),
        (reducer, current) ->
            reducer.gates().deliveries().settled(current, ref.point(), ref.channel(), ref.key()));
  }
}
