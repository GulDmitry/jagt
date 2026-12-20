package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterVerdictsBuilder.masterVerdicts;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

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
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterVerdictsFreshFindingsTest {

  @TempDir private Path root;

  private ConfigFile.ArbiterConfig acting;
  private TaskState reviewPending;
  private StateService state;
  private MasterVerdicts verdicts;
  private MasterVerdict cartGuardInverted;
  private MasterVerdict orderGuardFlip;
  private MasterVerdict paymentGuardFlip;
  private MasterVerdict invoiceGuardFlip;

  @BeforeEach
  void setUp() throws Exception {
    TestMasterVerdictsBuilder round = masterVerdicts().withRoot(root);
    state = stateService().withRoot(root).build();
    acting = round.acting();
    reviewPending = round.reviewPending();
    verdicts =
        round.verdicts(
            state,
            mock(SessionRelay.class),
            mock(SessionTyping.class),
            mock(MasterShip.class),
            new MasterDecisions(mock(WorktreeChanges.class)),
            mock(AgentStatusReports.class));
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
                        "Payment.java", "the guard is inverted", "", "blocking", "", "behaviour"))),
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
                        "Invoice.java", "the guard is inverted", "", "blocking", "", "behaviour"))),
            List.of(),
            List.of(),
            4,
            "");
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
