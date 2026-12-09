package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.TestRolesRootBuilder.rolesRoot;
import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.job.verdict.TestMasterClaimsBuilder.masterClaims;
import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.master.MasterShip;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.PanelDecision;
import dev.jagt.orchestrator.service.master.ReviewKind;
import dev.jagt.orchestrator.service.master.RoleFinding;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import lombok.Getter;
import org.mockito.ArgumentMatchers;

@Getter
public final class FakeMasterVerdictWorld {

  private final SessionRelay sessions = mock(SessionRelay.class);
  private final SessionTyping typing = mock(SessionTyping.class);
  private final MasterShip ship = mock(MasterShip.class);
  private final MasterAnswerPress answerPress = mock(MasterAnswerPress.class);
  private final MasterDecisions decisions = spy(new MasterDecisions(mock(WorktreeChanges.class)));
  private final ConfigFile.ArbiterConfig acting =
      new ConfigFile.ArbiterConfig("act", null, null, null, null);
  private final ConfigFile.ArbiterConfig judging =
      new ConfigFile.ArbiterConfig("judge", null, null, null, null);
  private final MasterVerdict guardFlipEarly =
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
  private final MasterVerdict guardInverted =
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
  private final MasterVerdict cartGuardInverted =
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
  private final MasterVerdict orderGuardFlip =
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
  private final MasterVerdict paymentGuardFlip =
      new MasterVerdict(
          ReviewKind.NOT_READY,
          List.of(
              new RoleFinding(
                  "developer",
                  new Finding(
                      "Payment.java", "the guard is inverted", "", "blocking", "", "behaviour"))),
          List.of(),
          List.of(),
          3,
          "");
  private final MasterVerdict invoiceGuardFlip =
      new MasterVerdict(
          ReviewKind.NOT_READY,
          List.of(
              new RoleFinding(
                  "developer",
                  new Finding(
                      "Invoice.java", "the guard is inverted", "", "blocking", "", "behaviour"))),
          List.of(),
          List.of(),
          4,
          "");
  private final MasterVerdict delayNeverPinned =
      new MasterVerdict(
          ReviewKind.NOT_READY,
          List.of(
              new RoleFinding(
                  "acceptance",
                  new Finding(
                      "Foo.java", "the delay is never pinned", "", "blocking", "delay", "test"))),
          List.of(),
          List.of(),
          1,
          "");
  private final MasterVerdict stillNeverPinned =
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
  private final MasterVerdict noTestPinsDelay =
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
  private final MasterVerdict neverPinnedAgain =
      new MasterVerdict(
          ReviewKind.NOT_READY,
          List.of(
              new RoleFinding(
                  "acceptance",
                  new Finding(
                      "Foo.java", "the delay is never pinned", "", "blocking", "delay", "test"))),
          List.of(),
          List.of(),
          4,
          "");
  private final MasterVerdict ready =
      new MasterVerdict(ReviewKind.READY, List.of(), List.of(), List.of(), 1, "");
  private final RoleFinding unguardedDelay =
      new RoleFinding(
          "acceptance",
          new Finding(
              "Foo.java",
              "the delay is never pinned",
              "unguarded delay",
              "blocking",
              "delay",
              "test"));
  private final MasterVerdict unguardedDelayR7 =
      new MasterVerdict(ReviewKind.NOT_READY, List.of(unguardedDelay), List.of(), List.of(), 7, "");
  private final TaskState reviewPending;
  private final StateService state;
  private final StepRelay relay;
  private final MasterVerdicts verdicts;
  private final MasterAnswers answers;

  public FakeMasterVerdictWorld(Path root) throws IOException {
    state = stateService().withRoot(root).build();
    rolesRoot().withRoot(root).build();
    relay = stepRelay().withRoot(root).build(state, sessions, typing, new FakeClock());
    MasterClaims claims = masterClaims().build(state, new FakeClock());
    reviewPending = aliasedTask("proj", root.toString(), TaskStatus.REVIEW_PENDING).build();
    verdicts = new MasterVerdicts(relay, ship, claims, decisions);
    answers = new MasterAnswers(relay, claims, decisions, answerPress);
  }

  public void shipPressYields(MasterAnswerPress.Result result) {
    when(answerPress.press(
            ArgumentMatchers.eq("ABC-1"),
            ArgumentMatchers.eq(reviewPending),
            ArgumentMatchers.eq(new Press.Move("ship")),
            ArgumentMatchers.any(),
            ArgumentMatchers.eq(acting)))
        .thenReturn(result);
  }

  public boolean decidesToShip(java.util.Optional<String> read) {
    return answers.decided(
        "ABC-1",
        reviewPending,
        "ship to push?",
        new PanelDecision("ship it", "", new Press.Move("ship")),
        read,
        acting);
  }
}
