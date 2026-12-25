package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterVerdictsBuilder.masterVerdicts;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterVerdictsSessionUntoldTest {

  @TempDir private Path root;

  private SessionRelay sessions;
  private ConfigFile.ArbiterConfig acting;
  private TaskState reviewPending;
  private StateService state;
  private MasterVerdicts verdicts;
  private MasterVerdict guardFlipEarly;

  @BeforeEach
  void setUp() throws Exception {
    sessions = mock(SessionRelay.class);
    TestMasterVerdictsBuilder round = masterVerdicts().withRoot(root);
    acting = round.acting();
    state = stateService().withRoot(root).build();
    reviewPending = round.reviewPending();
    verdicts = round.verdicts(state, sessions, mock(), mock(), new MasterDecisions(mock()), mock());
    guardFlipEarly = round.guardInverted(0);
  }

  @Test
  void putsTheTaskBackLeavingItsSilenceToTheRowWhenTheSessionCouldNotBeTold() throws Exception {
    state.putTask("ABC-1", reviewPending);
    when(sessions.writeTaskContext(eq("ABC-1"), anyString()))
        .thenThrow(new PortFailure("no window"));

    assertThatThrownBy(() -> verdicts.act("ABC-1", reviewPending, guardFlipEarly, acting))
        .isInstanceOf(IllegalStateException.class);

    assertThat(state.task("ABC-1").orElseThrow())
        .returns(TaskStatus.REVIEW_PENDING, taskState -> taskState.standing().status())
        .returns(false, taskState -> taskState.work().stopped());
  }

  @Test
  void leavesTaskThatMovedOnWhenTheSessionCouldNotBeTold() throws Exception {
    Turn shipTurn = new Turn("ship", 9, "d", 7_000, Map.of(), List.of());
    state.putTask("ABC-1", reviewPending);
    when(sessions.writeTaskContext(eq("ABC-1"), anyString()))
        .thenAnswer(_ -> {
          state.updateTask(
              "ABC-1",
              live ->
                  live.withStatus(TaskStatus.SHIPPING, null, 7_000)
                      .withWork(w -> w.withTurn(shipTurn)));
          throw new PortFailure("no window");
        });

    assertThatThrownBy(() -> verdicts.act("ABC-1", reviewPending, guardFlipEarly, acting))
        .isInstanceOf(IllegalStateException.class);

    assertThat(state.task("ABC-1").orElseThrow())
        .returns(TaskStatus.SHIPPING, taskState -> taskState.standing().status())
        .returns(false, taskState -> taskState.work().stopped());
  }
}
