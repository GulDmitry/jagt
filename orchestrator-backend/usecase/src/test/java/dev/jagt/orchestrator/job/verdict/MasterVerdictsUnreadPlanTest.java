package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterVerdictsBuilder.masterVerdicts;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ReviewKind;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterVerdictsUnreadPlanTest {

  @TempDir private Path root;

  private SessionRelay sessions;
  private ConfigFile.ArbiterConfig acting;
  private StateService state;
  private MasterVerdicts verdicts;

  @BeforeEach
  void setUp() throws Exception {
    sessions = mock(SessionRelay.class);
    TestMasterVerdictsBuilder round = masterVerdicts().withRoot(root);
    acting = round.acting();
    state = stateService().withRoot(root).build();
    verdicts = round.verdicts(state, sessions, mock(), mock(), new MasterDecisions(mock()), mock());
  }

  @Test
  void leavesAnUnreadPlanPendingForTheHumansApprovalAndTellsTheSessionNothing() {
    TaskState planned =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING)
            .gate(gb -> gb.planGate(PlanGate.REQUIRED))
            .build();
    state.putTask("ABC-1", planned);

    Acted moved =
        verdicts.act(
            "ABC-1",
            planned,
            new MasterVerdict(
                ReviewKind.UNREAD,
                List.of(),
                List.of(),
                List.of("The planner could not read the round: no answer"),
                1,
                ""),
            acting);

    TaskState after = state.task("ABC-1").orElseThrow();
    assertThat(moved.didMove()).isFalse();
    assertThat(after.standing().status()).isEqualTo(TaskStatus.PLAN_PENDING);
    assertThat(after.standing().report()).isNotEqualTo(AgentReport.QUESTION);
    assertThat(after.work().turnOrNone().step()).isNotEqualTo(Step.ASKED_HUMAN.id());
    assertThat(after.gate().planGate()).isEqualTo(PlanGate.REQUIRED);
    verify(sessions, never()).writeTaskContext(anyString(), anyString());
  }
}
