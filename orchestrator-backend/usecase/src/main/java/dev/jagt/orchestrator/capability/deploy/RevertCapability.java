package dev.jagt.orchestrator.capability.deploy;

import dev.jagt.orchestrator.flow.StepPolicy;
import dev.jagt.orchestrator.flow.Turns;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.capability.TaskCapability;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.OwedStops;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RevertCapability implements TaskCapability {

  private final RevertService reverts;
  private final ConfigService config;
  private final OwedStops owed;

  @Override
  public TaskAction action() {
    return TaskAction.REVERT;
  }

  @Override
  public Outcome run(String taskId) {
    return unownedOnceReverted(taskId, reverts.revert(taskId));
  }

  @Override
  public Outcome run(String taskId, String pick) {
    return unownedOnceReverted(taskId, reverts.revertPicked(taskId, pick));
  }

  @Override
  public void vet(String pick) {}

  private Outcome unownedOnceReverted(String taskId, Outcome outcome) {
    if (outcome.kind() == Outcome.Kind.OK) {
      Turns.unownedOnceReverted(config.load().arbiter().profile())
          .ifPresent(right ->
              owed.owe(
                  taskId,
                  StepPolicy.StopRow.UNOWNED.due(right.keptByNoOne("the deploy is reverted"))));
    }
    return outcome;
  }
}
