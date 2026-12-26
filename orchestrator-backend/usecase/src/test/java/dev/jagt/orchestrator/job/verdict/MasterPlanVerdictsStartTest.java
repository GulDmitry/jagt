package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterPlanVerdictsBuilder.masterPlanVerdicts;
import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ReviewKind;
import dev.jagt.orchestrator.service.master.RoleFinding;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterPlanVerdictsStartTest {

  @TempDir private Path root;

  private SessionRelay sessions;
  private ConfigFile.ArbiterConfig acting;
  private ConfigFile.ArbiterConfig actingNoKeepList;
  private MasterVerdict planHolds;
  private StateService state;
  private MasterPlanVerdicts verdicts;
  private TaskState plainPlan;

  @BeforeEach
  void setUp() throws Exception {
    sessions = mock(SessionRelay.class);
    TestMasterPlanVerdictsBuilder plans = masterPlanVerdicts().withRoot(root);
    acting = plans.acting();
    actingNoKeepList = plans.actingNoKeepList();
    planHolds = plans.planHolds();
    state = stateService().withRoot(root).build();
    plainPlan = plans.plainPlan();
    verdicts = plans.build(state, sessions, mock(), mock(), new MasterDecisions(mock()), mock());
  }

  @Test
  void answersThePlansQuestionWithTheDecisionBeforeStartingTheSession() throws Exception {
    TaskState planned =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING)
            .standing(sb -> sb.message("admins only or every user?").report(AgentReport.QUESTION))
            .build();
    state.putTask("ABC-1", planned);

    verdicts.holds(
        "ABC-1",
        planned,
        new MasterVerdict(
            ReviewKind.READY,
            List.of(),
            List.of(
                new RoleFinding(
                    "planner",
                    new Finding(
                        "",
                        "the endpoint is for admins only, as the ticket says",
                        "decided",
                        "noise",
                        "",
                        "scope"))),
            List.of(),
            1,
            ""),
        acting);

    verify(sessions).writeTaskContext(eq("ABC-1"), contains("answered your question"));
    verify(sessions)
        .writeTaskContext(
            eq("ABC-1"), contains("the endpoint is for admins only, as the ticket says"));
    verify(sessions).writeTaskContext(eq("ABC-1"), contains("the plan holds."));
  }

  @Test
  void startsNothingOnPlanTheSessionWasAlreadyToldHolds() throws Exception {
    state.putTask("ABC-1", plainPlan);

    Acted moved = verdicts.holds("ABC-1", plainPlan, planHolds, actingNoKeepList);

    assertThat(moved.didMove()).isFalse();
    assertThat(state.task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.PLAN_PENDING);
  }

  @Test
  void startsNoSessionOnPlanWhereNoMasterCaseAllowsTheApproval() throws Exception {
    Files.delete(root.resolve("roles/master/cases.md.dist"));
    state.putTask("ABC-1", plainPlan);

    Acted moved = verdicts.holds("ABC-1", plainPlan, planHolds, acting);

    assertThat(moved.didMove()).isFalse();
    assertThat(state.task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.PLAN_PENDING);
  }

  @Test
  void movesNothingOfPlanThatIsGoneFromTheState() throws Exception {
    TaskState task = aliasedTask("proj", root.toString(), TaskStatus.PLAN_PENDING).build();

    Acted moved =
        verdicts.holds(
            "ABC-1",
            task,
            new MasterVerdict(
                ReviewKind.READY,
                List.of(
                    new RoleFinding(
                        "developer",
                        new Finding("Foo.java", "wrong", "", "blocking", "", "behaviour"))),
                List.of(),
                List.of(),
                1,
                ""),
            actingNoKeepList);

    assertThat(moved.didMove()).isFalse();
  }
}
