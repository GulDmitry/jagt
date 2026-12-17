package dev.jagt.orchestrator.capability;

import dev.jagt.orchestrator.flow.HandOverStatuses;
import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.capability.TaskCapability;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.git.TrustedGitState;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.StepStanding;
import dev.jagt.orchestrator.task.turn.Step;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TrustCapability implements TaskCapability {

  static final String TRUSTED =
      "The human trusted your git config and hooks as they are now:"
          + " retry what the git-state precondition refused.";

  private final TrustedGitState trusted;
  private final StepRelay relay;
  private final StepStanding stepStanding;

  @Override
  public TaskAction action() {
    return TaskAction.TRUST;
  }

  @Override
  public Outcome run(String taskId) {
    String message = "trust " + taskId + ": its git config and hooks are trusted as they are now";
    return Outcome.ok(
        trusted.trust(taskId) && answer(taskId)
            ? message + "; its session is told to go on"
            : message);
  }

  private boolean answer(String taskId) {
    SessionStanding read = stepStanding.standing(taskId);
    if (read.status() != null && HandOverStatuses.awaitsItsInstruction(read.status())) {
      return relay.relay(taskId, Step.ANSWERED_UNDER, TRUSTED, StepRelay.Delivery.UNDER, read);
    }
    Step step =
        read.status() != null && StageStatuses.holdsPlan(read.status())
            ? Step.PLAN_ANSWERED
            : Step.ANSWERED;
    return relay.relay(taskId, step, TRUSTED, StepRelay.Delivery.CONTEXT, read);
  }
}
