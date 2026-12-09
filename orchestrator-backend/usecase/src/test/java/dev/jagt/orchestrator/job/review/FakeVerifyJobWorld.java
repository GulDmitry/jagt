package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.review.TestVerifyJobBuilder.verifyJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.Verification;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.turn.StepRelay;
import java.nio.file.Path;
import lombok.Getter;

@Getter
public final class FakeVerifyJobWorld {

  private final Verification verification = mock(Verification.class);
  private final AgentStatusReports statusReports = mock(AgentStatusReports.class);
  private final StepRelay relay = mock(StepRelay.class);
  private final StateService state;
  private final VerifyJob job;

  public FakeVerifyJobWorld(Path root) {
    state = stateService().withRoot(root).build();
    job = verifyJob().withRoot(root).build(state, verification, statusReports, relay);
  }
}
