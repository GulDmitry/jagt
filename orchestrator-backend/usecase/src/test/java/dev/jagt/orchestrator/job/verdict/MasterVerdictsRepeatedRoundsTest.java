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
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MasterVerdictsRepeatedRoundsTest {

  @TempDir private Path root;

  private ConfigFile.ArbiterConfig acting;
  private TaskState reviewPending;
  private StateService state;
  private MasterVerdicts verdicts;
  private MasterVerdict delayNeverPinned;
  private MasterVerdict stillNeverPinned;
  private MasterVerdict noTestPinsDelay;
  private MasterVerdict neverPinnedAgain;

  @BeforeEach
  void setUp() throws Exception {
    TestMasterVerdictsBuilder round = masterVerdicts().withRoot(root);
    acting = round.acting();
    state = stateService().withRoot(root).build();
    reviewPending = round.reviewPending();
    verdicts =
        round.verdicts(
            state,
            mock(SessionRelay.class),
            mock(SessionTyping.class),
            mock(MasterShip.class),
            new MasterDecisions(mock(WorktreeChanges.class)),
            mock(AgentStatusReports.class));
    delayNeverPinned =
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
                        "Foo.java", "the delay is never pinned", "", "blocking", "delay", "test"))),
            List.of(),
            List.of(),
            4,
            "");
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
}
