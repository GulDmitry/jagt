package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterPlanVerdictsBuilder.masterPlanVerdicts;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
import dev.jagt.orchestrator.service.turn.TaskMovedOn;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterPlanVerdictsTest {

  @TempDir private Path root;

  private SessionRelay sessions;
  private ConfigFile.ArbiterConfig acting;
  private MasterVerdict planHolds;
  private StateService state;
  private MasterPlanVerdicts verdicts;
  private TaskState plainPlan;

  @BeforeEach
  void setUp() throws Exception {
    sessions = mock(SessionRelay.class);
    TestMasterPlanVerdictsBuilder plans = masterPlanVerdicts().withRoot(root);
    acting = plans.acting();
    planHolds = plans.planHolds();
    state = stateService().withRoot(root).build();
    plainPlan = plans.plainPlan();
    verdicts = plans.build(state, sessions, mock(), mock(), new MasterDecisions(mock()), mock());
  }

  @Test
  void relaysNothingOfPlanTheHumanMovedWhileTheMasterRead() throws Exception {
    TaskState read = TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING).build();
    state.putTask("ABC-1", read);
    state.updateTask(
        "ABC-1",
        live ->
            live.withStatus(TaskStatus.IN_PROGRESS, null, 6_000)
                .withWork(w -> w.withTurn(new Turn("plan", 6, "d", 6_000, Map.of(), List.of()))));

    assertThatThrownBy(() ->
            verdicts.holds(
                "ABC-1",
                read,
                new MasterVerdict(ReviewKind.READY, List.of(), List.of(), List.of(), 0, ""),
                new ConfigFile.ArbiterConfig("act", null, null, List.of(), null)))
        .isInstanceOf(TaskMovedOn.class);

    verify(sessions, never()).writeTaskContext(anyString(), anyString());
    assertThat(state.task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.IN_PROGRESS);
  }

  @Test
  void pressesApprovalNoMasterCaseAllowsOncePerVerdictAcrossTicks() throws Exception {
    Files.createDirectories(root.resolve("roles/master"));
    Files.writeString(
        root.resolve("roles/master/cases.md"),
        "## approve-plan\n\nmove: approve-plan\nat: APPROVED\nby: master\nApproves.\n");
    state.putTask("ABC-1", plainPlan);

    Acted first = verdicts.holds("ABC-1", plainPlan, planHolds, acting);
    Acted second = verdicts.holds("ABC-1", state.task("ABC-1").orElseThrow(), planHolds, acting);

    assertThat(first.didMove()).isFalse();
    assertThat(second.didMove()).isFalse();
    assertThat(Files.readAllLines(root.resolve("records/misses.jsonl"))).hasSize(1);
  }
}
