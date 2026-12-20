package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterVerdictsBuilder.masterVerdicts;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.job.master.MasterShip;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ReviewKind;
import dev.jagt.orchestrator.service.master.RoleFinding;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterVerdictsPlanBackTest {

  @TempDir private Path root;

  private SessionRelay sessions;
  private ConfigFile.ArbiterConfig acting;
  private ConfigFile.ArbiterConfig judging;
  private StateService state;
  private MasterVerdicts verdicts;

  @BeforeEach
  void setUp() throws Exception {
    sessions = mock(SessionRelay.class);
    TestMasterVerdictsBuilder round = masterVerdicts().withRoot(root);
    acting = round.acting();
    judging = round.judging();
    state = stateService().withRoot(root).build();
    verdicts =
        round.verdicts(
            state,
            sessions,
            mock(SessionTyping.class),
            mock(MasterShip.class),
            new MasterDecisions(mock(WorktreeChanges.class)),
            mock(AgentStatusReports.class));
  }

  @Test
  void keepsThePlanGateClosedWhenTheMasterSendsThePlanBack() throws Exception {
    TaskState planned =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING)
            .gate(gb -> gb.planGate(PlanGate.REQUIRED))
            .build();
    state.putTask("ABC-1", planned);

    verdicts.act(
        "ABC-1",
        planned,
        new MasterVerdict(
            ReviewKind.NOT_READY,
            List.of(
                new RoleFinding(
                    "planner",
                    new Finding("plan.md", "misses the migration", "", "wrong", "", "missing"))),
            List.of(),
            List.of(),
            1,
            ""),
        acting);

    assertThat(state.task("ABC-1").orElseThrow().gate().planGate()).isEqualTo(PlanGate.REQUIRED);
  }

  @Test
  void sendsPlanThatMissesTheTicketBackToBeReworked() throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(
        root.resolve("roles/session/brief.md.dist"), "## plan-not-ready\n\nrework the plan\n");
    TaskState planned =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING).build();
    state.putTask("ABC-1", planned);

    verdicts.act(
        "ABC-1",
        planned,
        new MasterVerdict(
            ReviewKind.NOT_READY,
            List.of(
                new RoleFinding(
                    "planner",
                    new Finding(
                        "plan.md",
                        "drops the v2 route the ticket keeps",
                        "",
                        "wrong",
                        "",
                        "missing"))),
            List.of(),
            List.of(),
            1,
            ""),
        judging);

    verify(sessions)
        .writeTaskContext(
            "ABC-1",
            "- [planner] plan.md — drops the v2 route the ticket keeps (missing)\n\n"
                + "rework the plan");
  }
}
