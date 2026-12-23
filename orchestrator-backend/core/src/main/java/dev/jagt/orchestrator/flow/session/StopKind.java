package dev.jagt.orchestrator.flow.session;

import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/** The stop region's states: none, or the way the standing stop ends. */
public enum StopKind {
  NONE,
  LIFT,
  HOST_READ,
  SESSION_ALIVE,
  SESSION_REPORT,
  DEPLOY_READ,
  INPUT_READ,
  VERIFY_READ,
  PAUSE;

  /** Every kind a stop can stand in but a human's pause. */
  public static StopKind[] withoutPause() {
    return Arrays.stream(values()).filter(kind -> kind != PAUSE).toArray(StopKind[]::new);
  }

  public static StopKind of(@Nullable TaskStop stop) {
    return stop == null ? NONE : of(stop.trigger());
  }

  public static StopKind of(TaskStop.Trigger trigger) {
    return of(
        Arrays.stream(TaskStop.Trigger.Ends.values())
            .filter(trigger::endsOn)
            .findFirst()
            .orElseThrow());
  }

  public static StopKind of(TaskStop.Trigger.Ends ends) {
    return valueOf(ends.name());
  }
}
