package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterVerdictsBuilder.masterVerdicts;
import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.master.MasterShip;
import dev.jagt.orchestrator.port.PortFailure;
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
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.TaskMovedOn;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class MasterVerdictsTest {

  @TempDir private Path root;

  private SessionRelay sessions;
  private SessionTyping typing;
  private MasterShip ship;
  private MasterDecisions decisions;
  private ConfigFile.ArbiterConfig acting;
  private ConfigFile.ArbiterConfig judging;
  private MasterVerdict guardInverted;
  private TaskState reviewPending;
  private StateService state;
  private MasterVerdicts verdicts;

  @BeforeEach
  void setUp() throws Exception {
    sessions = mock(SessionRelay.class);
    typing = mock(SessionTyping.class);
    ship = mock(MasterShip.class);
    decisions = spy(new MasterDecisions(mock(WorktreeChanges.class)));
    TestMasterVerdictsBuilder round = masterVerdicts().withRoot(root);
    acting = round.acting();
    judging = round.judging();
    guardInverted =
        new MasterVerdict(
            ReviewKind.NOT_READY,
            List.of(
                new RoleFinding(
                    "developer",
                    new Finding(
                        "Foo.java", "the guard is inverted", "", "blocking", "", "behaviour"))),
            List.of(),
            List.of(),
            1,
            "");
    state = stateService().withRoot(root).build();
    StepRelay relay = round.relay(state, sessions, typing);
    reviewPending = round.reviewPending();
    verdicts = round.verdicts(relay, ship, state, decisions, mock(AgentStatusReports.class));
  }

  @Test
  void sendsRoundThatIsNotReadyBackToWhoeverWroteTheCode() throws Exception {
    state.putTask("ABC-1", reviewPending);

    verdicts.act("ABC-1", reviewPending, guardInverted, acting);

    verify(sessions).writeTaskContext(eq("ABC-1"), contains("the guard is inverted"));
    verify(ship, never()).ship(anyString(), any());
  }

  @Test
  void takesNotReadyRoundBackToWorkSoTheFixedOneIsReadAgain() throws Exception {
    state.putTask("ABC-1", reviewPending);

    boolean moved = verdicts.act("ABC-1", reviewPending, guardInverted, acting);

    assertThat(moved).isTrue();
    assertThat(state.task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.IN_PROGRESS);
  }

  @Test
  void signsTheMoveItsVerdictTookAsTheMasters() throws Exception {
    state.putTask("ABC-1", reviewPending);

    verdicts.act("ABC-1", reviewPending, guardInverted, acting);

    assertThat(state.task("ABC-1").orElseThrow().standing().history().getLast().origin())
        .isEqualTo(ActionOrigin.MASTER);
  }

  @Test
  void recordsMissItsVerdictSetOffAsTheMasters() throws Exception {
    TaskState task = aliasedTask("proj", root.toString(), TaskStatus.CI_POLLING).build();
    state.putTask("ABC-1", task);

    verdicts.act("ABC-1", task, guardInverted, acting);

    assertThat(Files.readString(root.resolve("records/misses.jsonl")))
        .contains("\"step\":\"round-not-ready\"", "\"by\":\"master\"");
  }

  @Test
  void settlesWhatNotReadyRoundSentBackSoTheNextRoundDoesNotReopenIt() throws Exception {
    state.putTask("ABC-1", reviewPending);

    verdicts.act("ABC-1", reviewPending, guardInverted, acting);

    verify(decisions)
        .record(reviewPending, "- [developer] Foo.java — the guard is inverted (behaviour)");
  }

  @Test
  void settlesNoRequestForEvidenceSoTheSessionsAnswerCanStillChangeIt() throws Exception {
    state.putTask("ABC-1", reviewPending);

    verdicts.act(
        "ABC-1",
        reviewPending,
        new MasterVerdict(
            ReviewKind.NOT_READY,
            List.of(
                new RoleFinding(
                    "chaplain",
                    new Finding(
                        "Api.java",
                        "which caller still reads v2",
                        "",
                        "unproven",
                        "",
                        "behaviour")),
                new RoleFinding(
                    "developer",
                    new Finding(
                        "Foo.java", "the guard is inverted", "", "blocking", "", "behaviour"))),
            List.of(),
            List.of(),
            1,
            ""),
        acting);

    verify(decisions)
        .record(reviewPending, "- [developer] Foo.java — the guard is inverted (behaviour)");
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

  @Nested
  class RepeatedRounds {
    private MasterVerdict cartGuardInverted;
    private MasterVerdict orderGuardFlip;
    private MasterVerdict paymentGuardFlip;
    private MasterVerdict invoiceGuardFlip;
    private MasterVerdict delayNeverPinned;
    private MasterVerdict stillNeverPinned;
    private MasterVerdict noTestPinsDelay;
    private MasterVerdict neverPinnedAgain;
    private RoleFinding unguardedDelay;
    private MasterVerdict unguardedDelayR7;

    @BeforeEach
    void setUp() throws Exception {
      cartGuardInverted =
          new MasterVerdict(
              ReviewKind.NOT_READY,
              List.of(
                  new RoleFinding(
                      "developer",
                      new Finding(
                          "Cart.java", "the guard is inverted", "", "blocking", "", "behaviour"))),
              List.of(),
              List.of(),
              1,
              "");
      orderGuardFlip =
          new MasterVerdict(
              ReviewKind.NOT_READY,
              List.of(
                  new RoleFinding(
                      "developer",
                      new Finding(
                          "Order.java", "the guard is inverted", "", "blocking", "", "behaviour"))),
              List.of(),
              List.of(),
              2,
              "");
      paymentGuardFlip =
          new MasterVerdict(
              ReviewKind.NOT_READY,
              List.of(
                  new RoleFinding(
                      "developer",
                      new Finding(
                          "Payment.java",
                          "the guard is inverted",
                          "",
                          "blocking",
                          "",
                          "behaviour"))),
              List.of(),
              List.of(),
              3,
              "");
      invoiceGuardFlip =
          new MasterVerdict(
              ReviewKind.NOT_READY,
              List.of(
                  new RoleFinding(
                      "developer",
                      new Finding(
                          "Invoice.java",
                          "the guard is inverted",
                          "",
                          "blocking",
                          "",
                          "behaviour"))),
              List.of(),
              List.of(),
              4,
              "");
      delayNeverPinned =
          new MasterVerdict(
              ReviewKind.NOT_READY,
              List.of(
                  new RoleFinding(
                      "acceptance",
                      new Finding(
                          "Foo.java",
                          "the delay is never pinned",
                          "",
                          "blocking",
                          "delay",
                          "test"))),
              List.of(),
              List.of(),
              1,
              "");
      stillNeverPinned =
          new MasterVerdict(
              ReviewKind.NOT_READY,
              List.of(
                  new RoleFinding(
                      "acceptance",
                      new Finding(
                          "Foo.java",
                          "the delay is still never pinned",
                          "",
                          "blocking",
                          "delay",
                          "test"))),
              List.of(),
              List.of(),
              2,
              "");
      noTestPinsDelay =
          new MasterVerdict(
              ReviewKind.NOT_READY,
              List.of(
                  new RoleFinding(
                      "acceptance",
                      new Finding(
                          "Foo.java", "no test pins the delay", "", "blocking", "delay", "test"))),
              List.of(),
              List.of(),
              3,
              "");
      neverPinnedAgain =
          new MasterVerdict(
              ReviewKind.NOT_READY,
              List.of(
                  new RoleFinding(
                      "acceptance",
                      new Finding(
                          "Foo.java",
                          "the delay is never pinned",
                          "",
                          "blocking",
                          "delay",
                          "test"))),
              List.of(),
              List.of(),
              4,
              "");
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

    @Test
    void stopsTheTaskOnFourthRoundRunningThatOnlyRepeatsTheFirst() throws Exception {
      state.putTask("ABC-1", reviewPending);
      verdicts.act("ABC-1", state.task("ABC-1").orElseThrow(), delayNeverPinned, acting);
      state.updateTask(
          "ABC-1", handedBack -> handedBack.withStatus(TaskStatus.REVIEW_PENDING, "fixed", 1));
      verdicts.act("ABC-1", state.task("ABC-1").orElseThrow(), stillNeverPinned, acting);
      state.updateTask(
          "ABC-1", handedBack -> handedBack.withStatus(TaskStatus.REVIEW_PENDING, "fixed", 2));
      verdicts.act("ABC-1", state.task("ABC-1").orElseThrow(), noTestPinsDelay, acting);
      state.updateTask(
          "ABC-1", handedBack -> handedBack.withStatus(TaskStatus.REVIEW_PENDING, "fixed", 3));

      boolean moved =
          verdicts.act("ABC-1", state.task("ABC-1").orElseThrow(), neverPinnedAgain, acting);

      assertThat(moved).isFalse();
      assertThat(state.task("ABC-1").orElseThrow())
          .extracting(
              taskState -> taskState.standing().report(),
              done -> Objects.requireNonNull(done.work().stop()).trigger())
          .containsExactly(AgentReport.PLAIN, TaskStop.Trigger.ROUNDS);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
      "each session report was reworked,plan 1,plan 2,plan 3,plan 4,true,false",
      "the session reported the same each time,plan 1,plan 1,plan 1,plan 1,false,true"
    })
    void fourthReturnOfTheSameFindingsDependsOnWhatTheSessionReported(
        String situation,
        String first,
        String second,
        String third,
        String fourth,
        boolean moved,
        boolean stopped)
        throws Exception {
      state.putTask("ABC-1", reviewPending);
      state.updateTask(
          "ABC-1",
          handedBack ->
              handedBack
                  .withStatus(TaskStatus.REVIEW_PENDING, "plan", true, 1)
                  .withStanding(s -> s.withLastChangeOrigin(ActionOrigin.MCP))
                  .withStanding(s -> s.withLastChangeWhy(first)));
      verdicts.act("ABC-1", state.task("ABC-1").orElseThrow(), delayNeverPinned, acting);
      state.updateTask(
          "ABC-1",
          handedBack ->
              handedBack
                  .withStatus(TaskStatus.REVIEW_PENDING, "plan", true, 2)
                  .withStanding(s -> s.withLastChangeOrigin(ActionOrigin.MCP))
                  .withStanding(s -> s.withLastChangeWhy(second)));
      verdicts.act("ABC-1", state.task("ABC-1").orElseThrow(), stillNeverPinned, acting);
      state.updateTask(
          "ABC-1",
          handedBack ->
              handedBack
                  .withStatus(TaskStatus.REVIEW_PENDING, "plan", true, 3)
                  .withStanding(s -> s.withLastChangeOrigin(ActionOrigin.MCP))
                  .withStanding(s -> s.withLastChangeWhy(third)));
      verdicts.act("ABC-1", state.task("ABC-1").orElseThrow(), noTestPinsDelay, acting);
      state.updateTask(
          "ABC-1",
          handedBack ->
              handedBack
                  .withStatus(TaskStatus.REVIEW_PENDING, "plan", true, 4)
                  .withStanding(s -> s.withLastChangeOrigin(ActionOrigin.MCP))
                  .withStanding(s -> s.withLastChangeWhy(fourth)));

      boolean actual =
          verdicts.act("ABC-1", state.task("ABC-1").orElseThrow(), neverPinnedAgain, acting);

      assertThat(actual).isEqualTo(moved);
      assertThat(state.task("ABC-1").orElseThrow().work().stopped()).isEqualTo(stopped);
    }

    @Test
    void stopsTheTaskInsteadOfReturningFourthRoundOfFreshFindingsRunning() throws Exception {
      state.putTask("ABC-1", reviewPending);
      verdicts.act("ABC-1", state.task("ABC-1").orElseThrow(), cartGuardInverted, acting);
      state.updateTask(
          "ABC-1", handedBack -> handedBack.withStatus(TaskStatus.REVIEW_PENDING, "fixed", 1));
      verdicts.act("ABC-1", state.task("ABC-1").orElseThrow(), orderGuardFlip, acting);
      state.updateTask(
          "ABC-1", handedBack -> handedBack.withStatus(TaskStatus.REVIEW_PENDING, "fixed", 2));
      boolean third =
          verdicts.act("ABC-1", state.task("ABC-1").orElseThrow(), paymentGuardFlip, acting);
      boolean stoppedAfterThird = state.task("ABC-1").orElseThrow().work().stopped();
      state.updateTask(
          "ABC-1", handedBack -> handedBack.withStatus(TaskStatus.REVIEW_PENDING, "fixed", 3));

      boolean moved =
          verdicts.act("ABC-1", state.task("ABC-1").orElseThrow(), invoiceGuardFlip, acting);

      assertThat(third).isTrue();
      assertThat(stoppedAfterThird).isFalse();
      assertThat(moved).isFalse();
      assertThat(state.task("ABC-1").orElseThrow())
          .extracting(
              taskState -> taskState.standing().status(),
              done -> Objects.requireNonNull(done.work().stop()).trigger())
          .containsExactly(TaskStatus.REVIEW_PENDING, TaskStop.Trigger.ROUNDS);
    }
  }

  @Nested
  class WhenTaskMovedOn {
    private MasterVerdict guardFlipEarly;

    @BeforeEach
    void setUp() throws Exception {
      guardFlipEarly =
          new MasterVerdict(
              ReviewKind.NOT_READY,
              List.of(
                  new RoleFinding(
                      "developer",
                      new Finding(
                          "Foo.java", "the guard is inverted", "", "blocking", "", "behaviour"))),
              List.of(),
              List.of(),
              0,
              "");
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
      MasterVerdict verdict =
          new MasterVerdict(
              kind,
              List.of(
                  new RoleFinding(
                      "developer",
                      new Finding(
                          "Foo.java", "the guard is inverted", "", "blocking", "", "behaviour"))),
              List.of(),
              List.of("override the gate?"),
              0,
              "");

      assertThatThrownBy(() -> verdicts.act("ABC-1", reviewPending, verdict, acting))
          .isInstanceOf(TaskMovedOn.class);

      verify(sessions, never()).writeTaskContext(anyString(), anyString());
      assertThat(state.task("ABC-1").orElseThrow().standing().status())
          .isEqualTo(TaskStatus.SHIPPING);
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

    @ParameterizedTest
    @CsvSource({"NOT_READY,REVIEW_PENDING", "QUESTION,REVIEW_PENDING"})
    void movesNothingOfTaskThatIsGoneFromTheState(ReviewKind kind, TaskStatus status)
        throws Exception {
      TaskState task =
          TaskStateBuilder.of("proj", root.toString(), status).ticket(tb -> tb.alias("a1")).build();

      boolean moved =
          verdicts.act(
              "ABC-1",
              task,
              new MasterVerdict(
                  kind,
                  List.of(
                      new RoleFinding(
                          "developer",
                          new Finding("Foo.java", "wrong", "", "blocking", "", "behaviour"))),
                  List.of(),
                  List.of(),
                  1,
                  ""),
              acting);

      assertThat(moved).isFalse();
    }
  }
}
