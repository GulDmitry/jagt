package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterVerdictsBuilder.masterVerdicts;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.job.master.MasterShip;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ShipResult;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterVerdictsShipNotDueLogTest {

  @TempDir private Path root;

  private MasterShip ship;
  private ConfigFile.ArbiterConfig acting;
  private MasterVerdict ready;
  private TaskState reviewPending;
  private StateService state;
  private MasterVerdicts verdicts;

  @BeforeEach
  void setUp() throws Exception {
    ship = mock(MasterShip.class);
    TestMasterVerdictsBuilder round = masterVerdicts().withRoot(root);
    acting = round.acting();
    ready = round.ready(1);
    state = stateService().withRoot(root).build();
    reviewPending = round.reviewPending();
    verdicts =
        round.verdicts(
            state,
            mock(SessionRelay.class),
            mock(SessionTyping.class),
            ship,
            new MasterDecisions(mock(WorktreeChanges.class)),
            mock(AgentStatusReports.class));
  }

  @Test
  void logsTheTaskAndTheCauseWhereTheShipIsNotDue() throws Exception {
    state.putTask("ABC-1", reviewPending);
    when(ship.ship("ABC-1", reviewPending)).thenReturn(ShipResult.LOOP_STOPPED);

    try (FakeLogCapture log = new FakeLogCapture(MasterVerdicts.class)) {
      verdicts.act("ABC-1", reviewPending, ready, acting);

      assertThat(log.events()).hasSize(1);
      assertThat(log.events().getFirst().getFormattedMessage()).isEqualTo("master ship not due");
      assertThat(log.events().getFirst().getKeyValuePairs())
          .extracting(pair -> pair.key + "=" + pair.value)
          .contains("task=ABC-1", "cause=loop stop");
    }
  }

  @Test
  void logsStandingCauseOnceWhileTheVerdictIsReadAgain() throws Exception {
    state.putTask("ABC-1", reviewPending);
    when(ship.ship("ABC-1", reviewPending)).thenReturn(ShipResult.DRAFTS_HELD);

    try (FakeLogCapture log = new FakeLogCapture(MasterVerdicts.class)) {
      verdicts.act("ABC-1", reviewPending, ready, acting);
      verdicts.act("ABC-1", reviewPending, ready, acting);

      assertThat(log.events()).hasSize(1);
    }
  }

  @Test
  void logsTheCauseAgainWhenItChanges() throws Exception {
    state.putTask("ABC-1", reviewPending);
    when(ship.ship("ABC-1", reviewPending))
        .thenReturn(ShipResult.DRAFTS_HELD, ShipResult.FINDINGS_AWAITING);

    try (FakeLogCapture log = new FakeLogCapture(MasterVerdicts.class)) {
      verdicts.act("ABC-1", reviewPending, ready, acting);
      verdicts.act("ABC-1", reviewPending, ready, acting);

      assertThat(log.events())
          .flatExtracting(ILoggingEvent::getKeyValuePairs)
          .extracting(pair -> pair.key + "=" + pair.value)
          .contains("cause=drafts held for the human", "cause=findings awaiting");
    }
  }
}
