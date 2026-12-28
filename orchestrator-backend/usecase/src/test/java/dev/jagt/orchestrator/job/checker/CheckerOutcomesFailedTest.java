package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestAskedDeployBuilder.askedDeploy;
import static dev.jagt.orchestrator.job.checker.TestCheckerOutcomesBuilder.checkerOutcomes;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.acceptance.AcceptanceDecline;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckerOutcomesFailedTest {

  @TempDir private Path root;

  @Test
  void stopsOnAcceptanceFailedNamingTheFailureWhereTheReadOfTheDeclineFailed() {
    StateService state = stateService().withRoot(root).build();
    TaskState task = askedDeploy().build();
    state.putTask("ABC-42", task);

    AcceptanceEnding ending =
        checkerOutcomes()
            .build(mock(StepRelay.class), root, state)
            .declined(
                "ABC-42",
                AcceptanceDecline.failed("proj@0123456789abcdef", "no browser available"),
                false,
                false);

    assertThat(ending).isEqualTo(AcceptanceEnding.FAILED);
    assertThat(state.task("ABC-42").orElseThrow().standing().owedStops())
        .singleElement()
        .satisfies(owed -> {
          assertThat(owed.trigger()).isEqualTo(TaskStop.Trigger.ACCEPTANCE_FAILED);
          assertThat(owed.evidence()).contains("no browser available");
        });
  }

  @Tag("scenario:task-stops/a-failed-acceptance-check-is-lifted-like-a-guard")
  @Test
  void stopsOnAcceptanceFailedNamingTheFailureWhereTheCheckFailed() {
    StateService state = stateService().withRoot(root).build();
    TaskState task = askedDeploy().build();
    state.putTask("ABC-42", task);
    AcceptanceVerdict verdict =
        AcceptanceVerdict.failed("proj@0123456789abcdef", "no browser available");

    AcceptanceEnding ending =
        checkerOutcomes().build(mock(StepRelay.class), root, state).apply("ABC-42", task, verdict);

    assertThat(ending).isEqualTo(AcceptanceEnding.FAILED);
    assertThat(state.task("ABC-42").orElseThrow().standing().owedStops())
        .singleElement()
        .satisfies(
            owed -> assertThat(owed.trigger()).isEqualTo(TaskStop.Trigger.ACCEPTANCE_FAILED),
            owed -> assertThat(owed.evidence()).contains("no browser available"));
  }
}
