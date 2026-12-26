package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterVerdictsBuilder.masterVerdicts;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.master.MasterShip;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ReviewKind;
import dev.jagt.orchestrator.service.master.ShipResult;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Writing;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterVerdictsWritingTest {

  @TempDir private Path root;

  private final MasterDecisions decisions = spy(new MasterDecisions(mock(WorktreeChanges.class)));
  private final MasterShip ship = mock(MasterShip.class);

  private ConfigFile.ArbiterConfig acting;
  private TaskState reviewPending;
  private MasterVerdicts verdicts;

  @BeforeEach
  void setUp() throws Exception {
    TestMasterVerdictsBuilder round = masterVerdicts().withRoot(root);
    StateService state = stateService().withRoot(root).build();
    acting = round.acting();
    reviewPending = round.reviewPending();
    state.putTask("ABC-1", reviewPending);
    verdicts = round.verdicts(state, mock(), mock(), ship, decisions, mock());
  }

  @Test
  @Tag("scenario:unattended-work/a-task-moved-on-while-a-job-read-it")
  void answersUnmovedAndGoneWhereTheUnreadRoundCouldNotBeRecordedForTheRemovedWorktree() {
    doReturn(new Writing.Gone("/removed")).when(decisions).returned(any(), anyLong(), any());
    MasterVerdict unread =
        new MasterVerdict(ReviewKind.UNREAD, List.of(), List.of(), List.of("no answer"), 1, "");

    Acted acted = verdicts.act("ABC-1", reviewPending, unread, acting);

    assertThat(acted).isEqualTo(new Acted(false, new Writing.Gone("/removed")));
  }

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void answersMovedAndUnwrittenWhereTheShipWasMadeAndTheStandingCauseCouldNotBeCleared() {
    when(ship.ship(anyString(), any())).thenReturn(ShipResult.SHIPPED);
    doReturn(new Writing.Unwritten("disk full")).when(decisions).shipped(any());
    MasterVerdict ready =
        new MasterVerdict(ReviewKind.READY, List.of(), List.of(), List.of(), 1, "");

    Acted acted = verdicts.act("ABC-1", reviewPending, ready, acting);

    assertThat(acted).isEqualTo(new Acted(true, new Writing.Unwritten("disk full")));
  }

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void answersUnmovedAndUnwrittenWhereTheRoundCouldNotBeRecordedAndNothingWasShipped() {
    doReturn(new Writing.Unwritten("disk full")).when(decisions).returned(any(), anyLong(), any());
    ConfigFile.ArbiterConfig judging =
        new ConfigFile.ArbiterConfig("judge", null, null, null, null);
    MasterVerdict ready =
        new MasterVerdict(ReviewKind.READY, List.of(), List.of(), List.of(), 1, "");

    Acted acted = verdicts.act("ABC-1", reviewPending, ready, judging);

    assertThat(acted).isEqualTo(new Acted(false, new Writing.Unwritten("disk full")));
  }
}
