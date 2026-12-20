package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterVerdictsBuilder.masterVerdicts;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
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
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterVerdictsRepeatFindingsTest {

  @TempDir private Path root;

  private SessionRelay sessions;
  private MasterDecisions decisions;
  private ConfigFile.ArbiterConfig acting;
  private TaskState reviewPending;
  private StateService state;
  private MasterVerdicts verdicts;
  private RoleFinding unguardedDelay;
  private MasterVerdict unguardedDelayR7;

  @BeforeEach
  void setUp() throws Exception {
    sessions = mock(SessionRelay.class);
    TestMasterVerdictsBuilder round = masterVerdicts().withRoot(root);
    decisions = spy(new MasterDecisions(mock(WorktreeChanges.class)));
    acting = round.acting();
    state = stateService().withRoot(root).build();
    reviewPending = round.reviewPending();
    verdicts =
        round.verdicts(
            state,
            sessions,
            mock(SessionTyping.class),
            mock(MasterShip.class),
            decisions,
            mock(AgentStatusReports.class));
    unguardedDelay =
        new RoleFinding(
            "acceptance",
            new Finding(
                "Foo.java",
                "the delay is never pinned",
                "unguarded delay",
                "blocking",
                "delay",
                "test"));
    unguardedDelayR7 =
        new MasterVerdict(
            ReviewKind.NOT_READY, List.of(unguardedDelay), List.of(), List.of(), 7, "");
  }

  @Test
  void relaysFindingAnEarlierRoundMadeMarkedAsRepeat() throws Exception {
    state.putTask("ABC-1", reviewPending);
    decisions.returned(reviewPending, 3, List.of(unguardedDelay));

    verdicts.act("ABC-1", reviewPending, unguardedDelayR7, acting);

    verify(sessions)
        .writeTaskContext(
            eq("ABC-1"),
            contains(
                "- [acceptance] Foo.java delay — the delay is never pinned"
                    + " (unguarded delay, test) [repeat]"));
  }

  @Test
  void returnsSecondRoundOfRepeatsToTheSessionInsteadOfAskingAnyone() throws Exception {
    state.putTask("ABC-1", reviewPending);
    decisions.returned(reviewPending, 3, List.of(unguardedDelay));
    decisions.returned(reviewPending, 5, List.of(unguardedDelay));

    verdicts.act("ABC-1", reviewPending, unguardedDelayR7, acting);

    assertThat(state.task("ABC-1").orElseThrow())
        .returns(AgentReport.PLAIN, taskState -> taskState.standing().report())
        .returns(TaskStatus.IN_PROGRESS, taskState -> taskState.standing().status());
  }
}
