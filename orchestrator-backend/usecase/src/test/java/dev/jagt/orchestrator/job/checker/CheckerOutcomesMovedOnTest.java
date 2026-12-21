package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestAcceptanceVerdictBuilder.acceptanceVerdict;
import static dev.jagt.orchestrator.job.TestAskedDeployBuilder.askedDeploy;
import static dev.jagt.orchestrator.job.checker.TestCheckerOutcomesBuilder.checkerOutcomes;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.TaskMovedOn;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckerOutcomesMovedOnTest {

  @TempDir private Path root;

  @Test
  void dropsTheRoundWithoutFailingWhereTheTaskMovedOnWhileTheCheckRead() {
    StateService state = stateService().withRoot(root).build();
    StepRelay relay = mock(StepRelay.class);
    when(relay.relay(
            anyString(), eq(Step.ACCEPTANCE_ROUND), anyString(), any(), any(StepRelay.Claim.class)))
        .thenThrow(new TaskMovedOn("ABC-42"));
    CheckerOutcomes outcomes = checkerOutcomes().build(relay, root, state);
    TaskState task = askedDeploy().build();
    state.putTask("ABC-42", task);
    AcceptanceVerdict verdict = acceptanceVerdict().notMet("login works", "GET /me 500").build();

    AcceptanceEnding ending = outcomes.apply("ABC-42", task, verdict);

    assertThat(ending).isEqualTo(AcceptanceEnding.NOT_MET);
    assertThat(state.task("ABC-42").orElseThrow()).isEqualTo(task);
  }
}
