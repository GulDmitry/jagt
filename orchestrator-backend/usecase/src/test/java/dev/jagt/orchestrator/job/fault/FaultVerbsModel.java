package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.capability.PlanCapability;
import dev.jagt.orchestrator.capability.SweepCapability;
import dev.jagt.orchestrator.capability.TrustCapability;
import dev.jagt.orchestrator.capability.code.CodeCapability;
import dev.jagt.orchestrator.capability.code.CodeLauncher;
import dev.jagt.orchestrator.capability.deploy.RevertCapability;
import dev.jagt.orchestrator.capability.deploy.RevertService;
import dev.jagt.orchestrator.capability.stop.PauseCapability;
import dev.jagt.orchestrator.flow.capability.TaskCapability;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.OwedStops;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.git.TrustedGitState;
import dev.jagt.orchestrator.service.plan.PlanApproval;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.StepStanding;
import dev.jagt.orchestrator.testing.FakeClock;
import java.util.List;
import java.util.stream.Stream;
import org.mockito.Mockito;

/**
 * The capabilities of the board's other verbs, built as production builds them over collaborators
 * no schedule scripts: a verb pressed reaches one of them and throws {@link UnscriptedCallModel}.
 */
final class FaultVerbsModel {

  private final FaultSessionVerbsModel sessionVerbs = new FaultSessionVerbsModel();
  private final FaultOpeningVerbsModel openingVerbs = new FaultOpeningVerbsModel();
  private final CodeLauncher codeLauncher = FaultUnscriptedModel.port(CodeLauncher.class, "editor");
  private final RevertService revertService =
      FaultUnscriptedModel.port(RevertService.class, "revert");
  private final PlanApproval planApproval = FaultUnscriptedModel.port(PlanApproval.class, "plan");
  private final TrustedGitState trustedGitState =
      FaultUnscriptedModel.port(TrustedGitState.class, "trusted git");
  private final StepRelay stepRelay = FaultUnscriptedModel.port(StepRelay.class, "step relay");
  private final StepStanding stepStanding =
      FaultUnscriptedModel.port(StepStanding.class, "step standing");

  List<TaskCapability> build(
      StateService state, ConfigService config, TaskStops stops, ReviewSweepService sweeps) {
    List<TaskCapability> own =
        List.of(
            new CodeCapability(codeLauncher),
            new RevertCapability(revertService, config, new OwedStops(state, new FakeClock())),
            new PlanCapability(planApproval),
            new PauseCapability(stops),
            new SweepCapability(sweeps),
            new TrustCapability(trustedGitState, stepRelay, stepStanding));
    return Stream.of(
            sessionVerbs.build(state, config), openingVerbs.build(state, codeLauncher), own)
        .flatMap(List::stream)
        .toList();
  }

  void close() {
    sessionVerbs.close();
    openingVerbs.close();
    Stream.of(codeLauncher, revertService, planApproval, trustedGitState, stepRelay, stepStanding)
        .forEach(Mockito.framework()::clearInlineMock);
  }
}
