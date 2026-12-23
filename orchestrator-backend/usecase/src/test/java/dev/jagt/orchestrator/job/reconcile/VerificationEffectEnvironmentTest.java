package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.Verification;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VerificationEffectEnvironmentTest {

  @TempDir private Path root;

  @Test
  void anEnvironmentFailureOnTheTreeAlreadyFailedIsOneQuestionWithItsFixAndNoStop() {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        state
            .reducer()
            .gates()
            .told(
                TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build(),
                ToldOnce.Kind.VERIFY_OUTPUT,
                "Cannot connect to the Docker daemon at unix:///var/run/docker.sock"));
    Verification verification = mock(Verification.class);
    when(verification.failingOutsideTheDiff(any(), anyString())).thenReturn(List.of());
    StandingClaims claims = mock(StandingClaims.class);
    VerificationEffect effect =
        new VerificationEffect(
            verification,
            taskStops().withRoot(root).build(state, new FakeClock()),
            mock(AgentStatusReports.class),
            state,
            claims);

    effect.repeated("ABC-42");

    verify(claims).ask(eq("ABC-42"), eq(AgentReport.QUESTION), contains("Fix: start the stack"));
    assertThat(state.task("ABC-42").orElseThrow().work().stop()).isNull();
  }
}
