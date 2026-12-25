package dev.jagt.orchestrator.capability.stop;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.capability.TaskCapability;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.stop.StopLifts;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class LiftCapability implements TaskCapability {

  private final StopLifts lifts;
  private final SessionRelay sessions;

  @Override
  public TaskAction action() {
    return TaskAction.LIFT;
  }

  @Override
  public Outcome run(String taskId) {
    if (lifts.liftPressed(taskId)) {
      return Outcome.ok("lift " + taskId + " on the next tier: " + sessions.restartOnTier(taskId));
    }
    return Outcome.ok(
        "lift "
            + taskId
            + ": auto-review and the arbiter may move it again; its rounds count anew");
  }
}
