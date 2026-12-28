package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestFlowReportsBuilder.flowReports;
import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.config.role.RoleDefinitions;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.StopDoors;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.acceptance.AcceptanceDecline;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckerDeclineJobFlowTest {

  @TempDir private Path root;
  private StateService state;
  private CheckerOutcomes outcomes;

  @BeforeEach
  void deployedTaskAndOutcomesOverIt() {
    state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        aliasedTask("proj", "/wt", TaskStatus.DEPLOYED)
            .build()
            .withWork(w ->
                w.withDeployment(
                    new Deployment(
                        1,
                        List.of(Deployment.Target.of("proj", "dev").withMerge("0123456789abcdef")),
                        1,
                        "digest"))));
    outcomes =
        new CheckerOutcomes(
            RoleDefinitions.fromFile(Path.of("../../roles/acceptance/role.yml.dist")),
            mock(StepRelay.class),
            flowReports().claims(state, new FakeClock()),
            mock(StopDoors.class),
            state);
  }

  @Test
  void endsTheCheckDeclinedAndAsksNobodyWhereAcceptanceHasNoDispute() {
    AcceptanceEnding ending =
        outcomes.declined(
            "ABC-42", new AcceptanceDecline("proj@0123456789abcdef", "", ""), false, false);

    assertThat(ending).isEqualTo(AcceptanceEnding.DECLINED);
    assertThat(state.task("ABC-42").orElseThrow().standing().report()).isEqualTo(AgentReport.PLAIN);
  }

  @Test
  void putsFirstDisputeAsQuestionWhichTheMasterInActAnswersBeforeTheHuman() {
    AcceptanceEnding ending =
        outcomes.declined(
            "ABC-42",
            new AcceptanceDecline("proj@0123456789abcdef", "", "GET /list still unsorted"),
            false,
            false);

    TaskState asked = state.task("ABC-42").orElseThrow();
    assertThat(ending).isEqualTo(AcceptanceEnding.DISPUTED);
    assertThat(asked.standing().report()).isEqualTo(AgentReport.QUESTION);
    assertThat(asked.standing().status()).isEqualTo(TaskStatus.DEPLOYED);
    assertThat(asked.standing().message()).contains("GET /list still unsorted");
  }

  @Tag("scenario:acceptance/acceptance-disputes-again")
  @Test
  void putsSecondDisputeWhereOnlyTheHumanAnswersItWhereTheyKeepAccept() {
    AcceptanceEnding ending =
        outcomes.declined(
            "ABC-42",
            new AcceptanceDecline("proj@0123456789abcdef", "", "still unsorted after the answer"),
            true,
            true);

    assertThat(ending).isEqualTo(AcceptanceEnding.ESCALATED);
    assertThat(state.task("ABC-42").orElseThrow().standing().report())
        .isEqualTo(AgentReport.PERMISSION);
  }

  @Tag("scenario:acceptance/acceptance-disputes-again")
  @Test
  void putsSecondDisputeAsQuestionTheMasterAnswersWhereYouKeepNoAccept() {
    AcceptanceEnding ending =
        outcomes.declined(
            "ABC-42",
            new AcceptanceDecline("proj@0123456789abcdef", "", "still unsorted after the answer"),
            true,
            false);

    assertThat(ending).isEqualTo(AcceptanceEnding.ESCALATED);
    assertThat(state.task("ABC-42").orElseThrow().standing().report())
        .isEqualTo(AgentReport.QUESTION);
  }

  @Test
  void dropsDisputeOnShaThatIsNoLongerTheDeployTip() {
    AcceptanceEnding ending =
        outcomes.declined(
            "ABC-42", new AcceptanceDecline("proj@fedcba9876543210", "", "x"), false, false);

    assertThat(ending).isEqualTo(AcceptanceEnding.DROPPED);
    assertThat(state.task("ABC-42").orElseThrow().standing().report()).isEqualTo(AgentReport.PLAIN);
  }
}
