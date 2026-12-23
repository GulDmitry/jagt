package dev.jagt.orchestrator.job.conflict;

import static dev.jagt.orchestrator.job.TestConflictedTaskBuilder.conflictedTask;
import static dev.jagt.orchestrator.job.TestWaitingConflictBuilder.waitingConflict;
import static dev.jagt.orchestrator.job.conflict.TestConflictStallBuilder.conflictStall;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.job.deploy.DeployConflicts;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.presence.DowntimeRecord;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.time.Clock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConflictStallTest {

  private final ConfigService config = mock(ConfigService.class);
  private final Clock clock = mock(Clock.class);
  private final DowntimeRecord downtimes = mock(DowntimeRecord.class);

  @TempDir private Path root;

  private StateService state;
  private ConflictStall stall;
  private final DeployConflicts.WaitingConflict conflict = waitingConflict().build();

  @BeforeEach
  void conflictHandedToTheWatch() {
    state = stateService().withRoot(root).build();
    state.putTask("ABC-42", conflictedTask().build());
    stall = conflictStall().build(state, config, clock, downtimes);
    when(config.load()).thenReturn(conflictStall().config());
  }

  @Test
  void tellsTheHumanOnceWhenHandedConflictStopsMoving() {
    when(clock.millis()).thenReturn(1_000L, 1_201_000L, 2_401_000L);

    stall.watch("ABC-42", conflict);
    stall.watch("ABC-42", conflict);
    stall.watch("ABC-42", conflict);

    TaskState stalled = state.task("ABC-42").orElseThrow();
    assertThat(stalled.work().currentConflict(stalled.standing()))
        .hasValueSatisfying(watch -> assertThat(watch.stalled()).isTrue());
  }

  @Test
  void asksTheMasterInsteadOfTellingTheHumanOnTheFirstStallWhereItAnswers() {
    when(config.load()).thenReturn(conflictStall().withMasterMode("act").config());
    when(clock.millis()).thenReturn(1_000L, 1_201_000L);

    stall.watch("ABC-42", conflict);
    stall.watch("ABC-42", conflict);

    TaskState asked = state.task("ABC-42").orElseThrow();
    assertThat(asked.standing().report()).isEqualTo(AgentReport.QUESTION);
    assertThat(asked.standing().message())
        .contains("7 paths unmerged, 0 staged in /src/ABC-42-deploy");
    assertThat(asked.work().currentConflict(asked.standing()).orElseThrow().askedTheArbiter())
        .isTrue();
  }

  @Test
  void tellsTheHumanOnTheSecondStallOfConflictTheMasterWasAsked() {
    when(config.load()).thenReturn(conflictStall().withMasterMode("act").config());
    when(clock.millis()).thenReturn(1_000L, 1_201_000L, 2_401_000L);

    stall.watch("ABC-42", conflict);
    stall.watch("ABC-42", conflict);
    stall.watch("ABC-42", conflict);

    TaskState askedTwice = state.task("ABC-42").orElseThrow();
    assertThat(askedTwice.work().currentConflict(askedTwice.standing()).orElseThrow().told())
        .isNotNull();
  }

  @Test
  void tellsTheHumanOnTheFirstStallWhereQuestionOfTheSessionAlreadyStands() {
    state.putTask(
        "ABC-42", conflictedTask().build().withStanding(s -> s.withReport(AgentReport.QUESTION)));
    when(config.load()).thenReturn(conflictStall().withMasterMode("act").config());
    when(clock.millis()).thenReturn(1_000L, 1_201_000L);

    stall.watch("ABC-42", conflict);
    stall.watch("ABC-42", conflict);

    assertThat(
            state
                .task("ABC-42")
                .orElseThrow()
                .work()
                .currentConflict(state.task("ABC-42").orElseThrow().standing())
                .orElseThrow()
                .askedTheArbiter())
        .isFalse();
  }

  @Test
  void leavesConflictWhoseWorktreeChangedWithinTheWindowToTheSession() {
    when(clock.millis()).thenReturn(1_000L, 1_141_000L, 1_501_000L);
    DeployConflicts.WaitingConflict changed =
        waitingConflict().withProgress(new Conflict.Progress(7, 0, "b")).build();

    stall.watch("ABC-42", conflict);
    stall.watch("ABC-42", changed);
    stall.watch("ABC-42", changed);

    assertThat(
            state
                .task("ABC-42")
                .orElseThrow()
                .work()
                .currentConflict(state.task("ABC-42").orElseThrow().standing()))
        .hasValueSatisfying(watch -> assertThat(watch.stalled()).isFalse());
  }

  @Test
  void leavesConflictWhoseRedPipelineTheSessionIsFixingToTheSession() {
    when(clock.millis()).thenReturn(1_000L, 1_201_000L, 1_301_000L);
    stall.watch("ABC-42", conflict);
    state.updateTask(
        "ABC-42",
        task ->
            task.withWork(work ->
                work.withDeployment(
                    work.deploymentOrNone()
                        .withTarget("web", target -> target.withRedRead("https://ci/p/1")))));

    stall.watch("ABC-42", conflict);
    stall.watch("ABC-42", conflict);

    assertThat(
            state
                .task("ABC-42")
                .orElseThrow()
                .work()
                .currentConflict(state.task("ABC-42").orElseThrow().standing()))
        .hasValueSatisfying(watch -> assertThat(watch.stalled()).isFalse());
  }

  @Test
  void restartNeitherTellsTheHumanAgainNorHandsTheConflictAgain() {
    when(clock.millis()).thenReturn(1_000L, 1_201_000L, 3_601_000L, 4_801_000L);
    stall.watch("ABC-42", conflict);
    stall.watch("ABC-42", conflict);
    ConflictStall restarted =
        conflictStall().build(stateService().withRoot(root).build(), config, clock, downtimes);

    final boolean handed = restarted.handed("ABC-42");
    restarted.watch("ABC-42", conflict);
    restarted.watch("ABC-42", conflict);

    assertThat(handed).isTrue();
    assertThat(
            state
                .task("ABC-42")
                .orElseThrow()
                .work()
                .currentConflict(state.task("ABC-42").orElseThrow().standing())
                .orElseThrow()
                .told())
        .extracting(Conflict.Told::at)
        .isEqualTo(1_201_000L);
  }

  @Test
  void conflictFromNewDeployPressIsHandedAgain() {
    when(clock.millis()).thenReturn(1_000L);
    stall.watch("ABC-42", conflict);
    state.updateTask(
        "ABC-42",
        task ->
            new TaskReducer(
                    new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {})
                .deploys()
                .deployStepped(
                    task, new DeployStep.Conflicted("web", Deployment.Cause.MERGE), 900_000));

    boolean handed = stall.handed("ABC-42");

    assertThat(handed).isFalse();
  }

  @Test
  void pointsStalledRevertConflictAtTheRevertWorktreeAndRevert() {
    state.putTask("ABC-42", conflictedTask().withCause(Deployment.Cause.REVERT).build());
    DeployConflicts.WaitingConflict revert =
        waitingConflict().withWorktree(Path.of("/src/ABC-42-revert")).build();
    when(clock.millis()).thenReturn(1_000L, 1_201_000L);
    stall.watch("ABC-42", revert);
    try (FakeLogCapture log = new FakeLogCapture(ConflictStall.class)) {
      stall.watch("ABC-42", revert);

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getMessage()).isEqualTo("revert conflict stalled");
            assertThat(event.getKeyValuePairs())
                .anySatisfy(pair -> {
                  assertThat(pair.key).isEqualTo("fix");
                  assertThat(String.valueOf(pair.value))
                      .isEqualTo("resolve it in the revert worktree, git add, then revert ABC-42");
                });
          });
    }
  }
}
