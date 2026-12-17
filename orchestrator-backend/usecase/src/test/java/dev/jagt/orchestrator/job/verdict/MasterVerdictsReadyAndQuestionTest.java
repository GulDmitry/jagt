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
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.job.master.MasterShip;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ReviewKind;
import dev.jagt.orchestrator.service.master.ShipResult;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class MasterVerdictsReadyAndQuestionTest {

  @TempDir private Path root;

  private SessionRelay sessions;
  private SessionTyping typing;
  private MasterShip ship;
  private AgentStatusReports statusReports;
  private MasterDecisions decisions;
  private ConfigFile.ArbiterConfig acting;
  private ConfigFile.ArbiterConfig judging;
  private MasterVerdict ready;
  private TaskState reviewPending;
  private StateService state;
  private StepRelay relay;
  private MasterVerdicts verdicts;

  @BeforeEach
  void setUp() throws Exception {
    sessions = mock(SessionRelay.class);
    typing = mock(SessionTyping.class);
    ship = mock(MasterShip.class);
    statusReports = mock(AgentStatusReports.class);
    decisions = spy(new MasterDecisions(mock(WorktreeChanges.class)));
    TestMasterVerdictsBuilder round = masterVerdicts().withRoot(root);
    judging = round.judging();
    acting = round.acting();
    ready = new MasterVerdict(ReviewKind.READY, List.of(), List.of(), List.of(), 1, "");
    state = stateService().withRoot(root).build();
    relay = round.relay(state, sessions, typing);
    reviewPending = round.reviewPending();
    verdicts = round.verdicts(relay, ship, state, decisions, statusReports);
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
            .mrUrl("https://gitlab.example/g/p/-/merge_requests/7")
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
          .flatExtracting(event -> event.getKeyValuePairs())
          .extracting(pair -> pair.key + "=" + pair.value)
          .contains("cause=drafts held for the human", "cause=findings awaiting");
    }
  }

  @Test
  void putsTheReviewersQuestionToTheHumanThroughTheSessionThatWaitsOnTheAnswer() throws Exception {
    state.putTask("ABC-1", reviewPending);

    boolean moved =
        verdicts.act(
            "ABC-1",
            reviewPending,
            new MasterVerdict(
                ReviewKind.QUESTION,
                List.of(),
                List.of(),
                List.of("Add v3 beside v2, or replace it?"),
                1,
                ""),
            acting);

    assertThat(moved).isTrue();
    assertThat(state.task("ABC-1").orElseThrow())
        .returns(TaskStatus.IN_PROGRESS, taskState -> taskState.standing().status())
        .returns(AgentReport.QUESTION, taskState -> taskState.standing().report())
        .returns(
            "reviewer: Add v3 beside v2, or replace it?",
            taskState -> taskState.standing().message());
    verify(ship, never()).ship(anyString(), any());
  }

  @Test
  void asksTheSameQuestionOnce() throws Exception {
    state.putTask("ABC-1", reviewPending);
    OriginContext.as(
        ActionOrigin.MASTER,
        () ->
            relay.relay(
                "ABC-1",
                Step.ASKED_HUMAN,
                "The reviewer asked the human: Add v3 beside v2, or replace it?",
                StepRelay.Delivery.CONTEXT,
                SessionStanding.of(reviewPending)));

    boolean moved =
        verdicts.act(
            "ABC-1",
            state.task("ABC-1").orElseThrow(),
            new MasterVerdict(
                ReviewKind.QUESTION,
                List.of(),
                List.of(),
                List.of("Add v3 beside v2, or replace it?"),
                1,
                ""),
            acting);

    assertThat(moved).isFalse();
    assertThat(state.task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.REVIEW_PENDING);
  }
}
