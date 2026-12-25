package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestAcceptanceVerdictBuilder.acceptanceVerdict;
import static dev.jagt.orchestrator.job.TestAgentStatusMessageBuilder.agentStatusMessage;
import static dev.jagt.orchestrator.job.TestAgentStatusReportsBuilder.agentStatusReports;
import static dev.jagt.orchestrator.job.TestAskedDeployBuilder.askedDeploy;
import static dev.jagt.orchestrator.job.TestRolesRootBuilder.rolesRoot;
import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.job.TestTaskTurnsBuilder.taskTurns;
import static dev.jagt.orchestrator.job.checker.TestCheckerOutcomesBuilder.checkerOutcomes;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckerOutcomesReportsTest {

  private final SessionRelay sessions = mock(SessionRelay.class);
  private final ConfigService config = mock(ConfigService.class);

  @TempDir private Path root;

  private StateService state;
  private StepRelay relay;
  private AgentStatusReports reports;
  private TaskState task;

  @BeforeEach
  void deployedTaskWaitingOnAcceptance() throws IOException {
    rolesRoot().withRoot(root).build();
    state = stateService().withRoot(root).build();
    when(config.load()).thenReturn(ConfigFile.defaults());
    relay = stepRelay().withRoot(root).build(state, sessions, (_, _) -> "said", new FakeClock());
    reports = agentStatusReports().build(state, mock(WorktreeChanges.class), config);
    task = askedDeploy().withWorktree(root.toString()).withAlias("a1").build();
  }

  @Test
  void movesDeployedTaskToInProgressAndHoldsItThereUntilTheSessionReportsNoChanges() {
    state.putTask("ABC-42", task);

    checkerOutcomes()
        .build(relay, root, state)
        .apply(
            "ABC-42",
            task,
            acceptanceVerdict().notMet("login works", "GET /me answered 500").build());
    TaskState relayed = state.task("ABC-42").orElseThrow();
    reports.report(agentStatusMessage().build(), "ABC-42");

    assertThat(relayed.standing().status()).isEqualTo(TaskStatus.IN_PROGRESS);
    TaskState answered = state.task("ABC-42").orElseThrow();
    assertThat(answered.standing().status()).isEqualTo(TaskStatus.DEPLOYED);
    assertThat(answered.standing().report()).isEqualTo(AgentReport.NO_CHANGES);
  }

  @Test
  void holdsDeployedWhereTheSessionDeclinesRoundAfterItsQuestionWasAnsweredInsideTheRound() {
    state.putTask("ABC-42", task);

    checkerOutcomes()
        .build(relay, root, state)
        .apply(
            "ABC-42",
            task,
            acceptanceVerdict().notMet("login works", "GET /me answered 500").build());
    reports.report(
        agentStatusMessage().withMessage("which environment?").withOutcome("question").build(),
        "ABC-42");
    taskTurns()
        .build(state, new FakeClock())
        .opened("ABC-42", "answered", "d2", TaskStatus.IN_PROGRESS);
    reports.report(agentStatusMessage().build(), "ABC-42");

    assertThat(state.task("ABC-42").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.DEPLOYED);
  }
}
