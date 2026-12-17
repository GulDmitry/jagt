package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestAcceptanceVerdictBuilder.acceptanceVerdict;
import static dev.jagt.orchestrator.job.TestAskedDeployBuilder.askedDeploy;
import static dev.jagt.orchestrator.job.TestRolesRootBuilder.rolesRoot;
import static dev.jagt.orchestrator.job.checker.TestCheckerOutcomesBuilder.checkerOutcomes;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckerOutcomesFlowTest {

  @TempDir private Path root;

  private StateService state;
  private AcceptanceVerdict notMet;
  private TaskState task;

  @BeforeEach
  void deployedTaskWaitingOnAcceptance() throws IOException {
    rolesRoot().withRoot(root).build();
    state = stateService().withRoot(root).build();
    notMet =
        acceptanceVerdict()
            .withRows(
                List.of(
                    new AcceptanceVerdict.Row(
                        "login works", AcceptanceVerdict.Status.NOT_MET, "GET /me answered 500")))
            .build();
    task = askedDeploy().withWorktree(root.toString()).withAlias("a1").build();
  }

  @Test
  void asksTheHumanThroughTheFlowWhereRowIsUnprovableAndKeepsTheStatusDeployed() {
    state.putTask("ABC-42", task);
    AcceptanceVerdict unprovable =
        acceptanceVerdict()
            .withRows(
                List.of(
                    new AcceptanceVerdict.Row(
                        "login works", AcceptanceVerdict.Status.UNPROVABLE, "no login")))
            .build();

    checkerOutcomes().build(mock(StepRelay.class), root, state).apply("ABC-42", task, unprovable);

    TaskState asked = state.task("ABC-42").orElseThrow();
    assertThat(asked.standing().status()).isEqualTo(TaskStatus.DEPLOYED);
    assertThat(asked.standing().report()).isEqualTo(AgentReport.QUESTION);
    assertThat(asked.standing().message()).contains("Acceptance could not prove");
  }

  @Test
  void refusesVerdictAtTheDoorWhereTheTaskWasClosedWhileAcceptanceRead() {
    StepRelay unused = mock(StepRelay.class);

    AcceptanceEnding ending =
        checkerOutcomes().build(unused, root, state).apply("ABC-42", task, notMet);

    assertThat(ending).isEqualTo(AcceptanceEnding.GONE);
    verifyNoInteractions(unused);
  }
}
