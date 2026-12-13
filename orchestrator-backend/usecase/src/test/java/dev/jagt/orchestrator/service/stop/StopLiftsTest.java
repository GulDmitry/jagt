package dev.jagt.orchestrator.service.stop;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.Budgets;
import dev.jagt.orchestrator.flow.Decision;
import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.flow.StandingMoves;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.stop.StopTriage;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import dev.jagt.orchestrator.task.usage.ModelTier;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StopLiftsTest {

  private final Clock clock = Clock.fixed(Instant.ofEpochMilli(100_000_000), ZoneOffset.UTC);

  private final TaskState polling =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build();

  @TempDir private Path root;

  private StateService state;
  private TaskStops stops;
  private StopLifts lifts;

  @BeforeEach
  void wire() {
    state = stateService().withRoot(root).build();
    stops = taskStops().withRoot(root).build(state, clock);
    lifts = taskStops().withRoot(root).lifts(state, clock);
  }

  @Test
  void journalsNothingWhenLiftClearsTheStop() throws IOException {
    state.putTask("ABC-42", polling);
    stops.stop("ABC-42", TaskStop.Trigger.CHECKS, "3 reads could not list the checks");

    lifts.lift("ABC-42");

    assertThat(Files.readAllLines(root.resolve("records/stops.jsonl"))).hasSize(1);
    assertThat(stops.stopped("ABC-42")).isFalse();
  }

  @Test
  void theMastersLiftSpendsItsBoundAndTheHumansLiftRestoresIt() {
    TaskStop stop = new TaskStop(TaskStop.Trigger.ROUNDS, 5, "verify sent 3 rounds");
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.stop(stop))
            .build());

    OriginContext.runAs(ActionOrigin.MASTER, () -> lifts.lift("ABC-42"));
    int afterTheMasters = state.task("ABC-42").orElseThrow().work().arbiterOrNone().liftedStops();
    stops.stop("ABC-42", TaskStop.Trigger.SHIPS, "4 ships");
    OriginContext.runAs(ActionOrigin.BOARD, () -> lifts.lift("ABC-42"));
    int afterTheHumans = state.task("ABC-42").orElseThrow().work().arbiterOrNone().liftedStops();

    assertThat(afterTheMasters).isEqualTo(1);
    assertThat(afterTheHumans).isZero();
  }

  @Test
  void humansLiftOfRepeatedFailureStartsOnTheNextTierAndRestoresTheMastersLifts() {
    TaskStop stop = new TaskStop(TaskStop.Trigger.UNCHANGED_FAILURE, 5, "unit-tests again");
    state.putTask(
        "ABC-42",
        state
            .reducer()
            .standIn()
            .arbiterLiftedStops(
                TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
                    .work(wb -> wb.stop(stop))
                    .build()
                    .withWork(w -> w.withTier(new ModelTier(List.of("sonnet", "opus"), 0))),
                1));

    boolean nextTier = lifts.liftPressed("ABC-42");

    TaskState escalated = state.task("ABC-42").orElseThrow();
    assertThat(nextTier).isTrue();
    assertThat(escalated.work().stopped()).isFalse();
    assertThat(Objects.requireNonNull(escalated.work().tier()).current()).isEqualTo("opus");
    assertThat(escalated.work().arbiterOrNone().liftedStops()).isZero();
  }

  @Test
  void liftOfRepeatedFailureVerifiesTheSameTreeAgain() {
    state.putTask(
        "ABC-42",
        state
            .reducer()
            .gates()
            .told(
                TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
                    .work(wb ->
                        wb.stop(
                            new TaskStop(TaskStop.Trigger.UNCHANGED_FAILURE, 5, "compile again")))
                    .build(),
                ToldOnce.Kind.VERIFY_FAILED,
                "tree-4f2a9c1"));

    lifts.liftPressed("ABC-42");

    assertThat(
            state
                .task("ABC-42")
                .orElseThrow()
                .round()
                .toldOrNone()
                .said(ToldOnce.Kind.VERIFY_FAILED, "tree-4f2a9c1"))
        .isFalse();
  }

  @Test
  void liftOfRepeatedFailureAtVerifyingIsNotStoppedAgainByTheNextReconcileTick() {
    StandingMoves standing = state.reducer().standing();
    state.putTask(
        "ABC-42",
        standing.verificationRepeated(
            standing.verificationStarted(
                TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING)
                    .work(wb ->
                        wb.stop(
                            new TaskStop(TaskStop.Trigger.UNCHANGED_FAILURE, 5, "compile again")))
                    .build(),
                clock.millis())));
    lifts.liftPressed("ABC-42");

    Decision decided =
        new Reconciliations(state, clock)
            .reconcile(
                "ABC-42", Budgets.uniform(Duration.ofMinutes(10)), Arbiter.Profile.OFF, () -> false)
            .decision();

    assertThat(decided).isEqualTo(new Decision.Stay());
  }

  @Test
  void triageIsWrittenOnlyWhileTheStopItWasReadForStillStands() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.SHIPS, 5, "4 ships")))
            .build());

    lifts.triaged("ABC-42", "ROUNDS@5", StopTriage.failed("a stop that is gone"));

    assertThat(Objects.requireNonNull(state.task("ABC-42").orElseThrow().work().stop()).triage())
        .isNull();
  }

  @Test
  void liftsAnyOtherStopOnItsOwnTierWithoutRaisingIt() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.ROUNDS, 5, "verify sent 3 rounds")))
            .build()
            .withWork(w -> w.withTier(new ModelTier(List.of("sonnet", "opus"), 0))));

    boolean nextTier = lifts.liftPressed("ABC-42");

    assertThat(nextTier).isFalse();
    assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isFalse();
    assertThat(Objects.requireNonNull(state.task("ABC-42").orElseThrow().work().tier()).current())
        .isEqualTo("sonnet");
  }

  @Test
  void spendsTheMastersLiftWhereTheMasterLiftsRepeatedFailureOnTheNextTier() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb ->
                wb.stop(new TaskStop(TaskStop.Trigger.UNCHANGED_FAILURE, 5, "unit-tests again")))
            .build()
            .withWork(w -> w.withTier(new ModelTier(List.of("sonnet", "opus"), 0))));

    OriginContext.as(ActionOrigin.MASTER, () -> lifts.liftPressed("ABC-42"));

    assertThat(state.task("ABC-42").orElseThrow().work().arbiterOrNone().liftedStops())
        .isEqualTo(1);
  }

  @Test
  void keepsVerbFromTheMasterWhereTheProfileNamesItsId() {
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    StopLifts masterLifts =
        taskStops()
            .withRoot(root)
            .withProfile(new Arbiter.Profile(MasterMode.ACT, Set.of("done")))
            .lifts(state, clock);

    assertThat(masterLifts.arbiterKeeps("ABC-42", TaskAction.DONE)).isTrue();
    assertThat(masterLifts.arbiterKeeps("ABC-42", TaskAction.TRUST)).isFalse();
  }
}
