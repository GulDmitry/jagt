package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterVerdictsBuilder.masterVerdicts;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.master.MasterShip;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ShipResult;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class MasterVerdictsShipTest {

  @TempDir private Path root;

  private MasterShip ship;
  private AgentStatusReports statusReports;
  private ConfigFile.ArbiterConfig acting;
  private ConfigFile.ArbiterConfig judging;
  private MasterVerdict ready;
  private TaskState reviewPending;
  private StateService state;
  private MasterVerdicts verdicts;

  @BeforeEach
  void setUp() throws Exception {
    ship = mock(MasterShip.class);
    statusReports = mock(AgentStatusReports.class);
    TestMasterVerdictsBuilder round = masterVerdicts().withRoot(root);
    judging = round.judging();
    acting = round.acting();
    ready = round.ready(1);
    state = stateService().withRoot(root).build();
    reviewPending = round.reviewPending();
    verdicts =
        round.verdicts(
            round.relay(state, mock(), mock()),
            ship,
            state,
            new MasterDecisions(mock()),
            statusReports);
  }

  @Test
  void shipsReadyRoundOnlyWhereHumanSaidTheReviewerStandsInForThem() throws Exception {
    state.putTask("ABC-1", reviewPending);
    when(ship.ship("ABC-1", reviewPending)).thenReturn(ShipResult.SHIPPED);

    boolean moved = verdicts.act("ABC-1", reviewPending, ready, acting);

    assertThat(moved).isTrue();
    verify(ship).ship("ABC-1", reviewPending);
    assertThat(state.task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.REVIEW_PENDING);
  }

  @Test
  void shipsNothingWhereTheHumanKeptThatStep() throws Exception {
    state.putTask("ABC-1", reviewPending);
    var kept = new ConfigFile.ArbiterConfig("act", null, null, List.of("ship"), null);

    boolean moved = verdicts.act("ABC-1", reviewPending, ready, kept);

    assertThat(moved).isFalse();
    verify(ship, never()).ship(anyString(), any());
  }

  @Test
  void leavesReadyRoundForTheHumanWhileTheReviewerOnlyJudges() throws Exception {
    state.putTask("ABC-1", reviewPending);

    boolean moved = verdicts.act("ABC-1", reviewPending, ready, judging);

    assertThat(moved).isFalse();
    verify(ship, never()).ship(anyString(), any());
  }

  @Test
  void movesNothingWhenTheShipWasNotOpened() throws Exception {
    state.putTask("ABC-1", reviewPending);
    when(ship.ship("ABC-1", reviewPending)).thenReturn(ShipResult.DRAFTS_HELD);

    boolean moved = verdicts.act("ABC-1", reviewPending, ready, acting);

    assertThat(moved).isFalse();
  }

  @Test
  void waitsOnTheRequestsChecksWhereTheRequestAlreadyHoldsEverything() throws Exception {
    TaskState shipped =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
            .repos(
                List.of(
                    TaskRepo.of("proj", root.toString())
                        .withMrUrl("https://gitlab.example/g/p/-/merge_requests/7")))
            .build();
    state.putTask("ABC-1", shipped);
    when(ship.ship("ABC-1", shipped)).thenReturn(ShipResult.HOLDS_EVERYTHING);

    boolean moved = verdicts.act("ABC-1", shipped, ready, acting);

    assertThat(moved).isTrue();
    verify(statusReports)
        .report(
            eq(TaskStatus.CI_POLLING),
            contains("https://gitlab.example/g/p/-/merge_requests/7"),
            eq("ABC-1"));
  }

  @Test
  void leavesReadyRoundForTheHumanWhereNothingIsNewAndNoRequestIsOpen() throws Exception {
    state.putTask("ABC-1", reviewPending);
    when(ship.ship("ABC-1", reviewPending)).thenReturn(ShipResult.HOLDS_EVERYTHING);

    boolean moved = verdicts.act("ABC-1", reviewPending, ready, acting);

    assertThat(moved).isFalse();
    verifyNoInteractions(statusReports);
  }

  @ParameterizedTest
  @EnumSource(
      value = ShipResult.class,
      names = {"REFUSED", "MERGED", "DRAFTS_HELD", "FINDINGS_AWAITING", "LOOP_STOPPED"})
  void staysWhereItIsForAnyOtherCauseTheShipIsNotDue(ShipResult cause) throws Exception {
    state.putTask("ABC-1", reviewPending);
    when(ship.ship("ABC-1", reviewPending)).thenReturn(cause);

    boolean moved = verdicts.act("ABC-1", reviewPending, ready, acting);

    assertThat(moved).isFalse();
    verifyNoInteractions(statusReports);
  }
}
