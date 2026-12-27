package dev.jagt.orchestrator.job.reconcile.verification;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.job.stop.BaseRedRecheck;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VerificationEffectDelegationTest {

  @TempDir private Path root;

  private final RepeatedFailure failure = mock(RepeatedFailure.class);
  private final BaseRedRecheck recheck = mock(BaseRedRecheck.class);
  private VerificationEffect effect;

  @BeforeEach
  void anEffectOverStateHoldingOneVerifyingTask() {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build());
    effect = new VerificationEffect(mock(AgentStatusReports.class), state, failure, recheck);
  }

  @Test
  void stopsTheTaskWhereVerificationFailedAlikeAgain() {
    effect.repeated("ABC-42");

    verify(failure).stop(eq("ABC-42"), any());
  }

  @Test
  void stopsNothingForTaskTheStateDoesNotHold() {
    effect.repeated("ABC-43");

    verify(failure, never()).stop(any(), any());
  }

  @Test
  void checksTheRedBaseAgainWhereTheTaskIsHeld() {
    effect.held("ABC-42");

    verify(recheck).recheck("ABC-42");
  }
}
