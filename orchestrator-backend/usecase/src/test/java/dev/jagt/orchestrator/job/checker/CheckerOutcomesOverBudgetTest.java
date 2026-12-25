package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestAskedDeployBuilder.askedDeploy;
import static dev.jagt.orchestrator.job.checker.TestCheckerOutcomesBuilder.checkerOutcomes;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckerOutcomesOverBudgetTest {

  @TempDir private Path root;

  @Tag("scenario:acceptance/a-check-over-its-spend-ceiling-stops-as-a-budget")
  @Test
  void stopsAsBudgetNamingTheKeyWhenTheCheckReachedItsSpendCeiling() {
    StateService state = stateService().withRoot(root).build();
    TaskState task = askedDeploy().build();
    state.putTask("ABC-42", task);
    AcceptanceVerdict verdict =
        AcceptanceVerdict.failed(
            "proj@0123456789abcdef", "spend ceiling reached: Reached maximum budget ($2.55)");

    AcceptanceEnding ending =
        checkerOutcomes().build(mock(StepRelay.class), root, state).apply("ABC-42", task, verdict);

    assertThat(ending).isEqualTo(AcceptanceEnding.OVER_BUDGET);
    assertThat(state.task("ABC-42").orElseThrow().standing().owedStops())
        .singleElement()
        .satisfies(owed -> {
          assertThat(owed.trigger()).isEqualTo(TaskStop.Trigger.BUDGET);
          assertThat(owed.evidence())
              .contains("Reached maximum budget ($2.55)", "orchestrator.assistant.maxCostUsd");
        });
  }
}
