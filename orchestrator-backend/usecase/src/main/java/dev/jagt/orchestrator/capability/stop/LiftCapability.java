package dev.jagt.orchestrator.capability.stop;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.capability.TaskCapability;
import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.stop.TaskStops;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class LiftCapability implements TaskCapability {

  private final TaskStops stops;
  private final AgentSessions sessions;

  @Override
  public TaskAction action() {
    return TaskAction.LIFT;
  }

  @Override
  public Outcome run(String taskId) {
    if (stops.liftPressed(taskId)) {
      return Outcome.ok("lift " + taskId + " on the next tier: " + sessions.restartOnTier(taskId));
    }
    return Outcome.ok(
        "lift "
            + taskId
            + ": auto-review and the arbiter may move it again; its rounds count anew");
  }
}
