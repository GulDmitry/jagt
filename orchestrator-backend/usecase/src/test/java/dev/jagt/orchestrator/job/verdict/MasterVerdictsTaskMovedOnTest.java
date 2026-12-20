package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterVerdictsBuilder.masterVerdicts;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ReviewKind;
import dev.jagt.orchestrator.service.turn.TaskMovedOn;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class MasterVerdictsTaskMovedOnTest {

  @TempDir private Path root;

  private SessionRelay sessions;
  private MasterDecisions decisions;
  private ConfigFile.ArbiterConfig acting;
  private TaskState reviewPending;
  private StateService state;
  private MasterVerdicts verdicts;
  private MasterVerdict guardFlipEarly;

  @BeforeEach
  void setUp() throws Exception {
    sessions = mock(SessionRelay.class);
    TestMasterVerdictsBuilder round = masterVerdicts().withRoot(root);
    decisions = spy(new MasterDecisions(mock()));
    state = stateService().withRoot(root).build();
    acting = round.acting();
    reviewPending = round.reviewPending();
    verdicts = round.verdicts(state, sessions, mock(), mock(), decisions, mock());
    guardFlipEarly = round.guardInverted(0);
  }

  @ParameterizedTest
  @EnumSource(
      value = ReviewKind.class,
      names = {"NOT_READY", "QUESTION"})
  void dropsVerdictOfTaskTheHumanShippedWhileTheMasterRead(ReviewKind kind) throws Exception {
    state.putTask("ABC-1", reviewPending);
    state.updateTask(
        "ABC-1",
        live ->
            live.withStatus(TaskStatus.SHIPPING, null, 6_000)
                .withWork(w -> w.withTurn(new Turn("ship", 6, "d", 6_000, Map.of(), List.of()))));
    MasterVerdict verdict = masterVerdicts().guardInverted(kind, List.of("override the gate?"), 0);

    assertThatThrownBy(() -> verdicts.act("ABC-1", reviewPending, verdict, acting))
        .isInstanceOf(TaskMovedOn.class);

    verify(sessions, never()).writeTaskContext(anyString(), anyString());
    assertThat(state.task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.SHIPPING);
  }

  @Test
  void countsNoRoundForVerdictDroppedBecauseTheTaskMovedOn() throws Exception {
    state.putTask("ABC-1", reviewPending);
    state.updateTask(
        "ABC-1",
        live ->
            live.withStatus(TaskStatus.SHIPPING, null, 6_000)
                .withWork(
                    work -> work.withTurn(new Turn("ship", 6, "d", 6_000, Map.of(), List.of()))));

    assertThatThrownBy(() -> verdicts.act("ABC-1", reviewPending, guardFlipEarly, acting))
        .isInstanceOf(TaskMovedOn.class);

    verify(decisions, never()).returned(any(), anyLong(), any());
  }
}
