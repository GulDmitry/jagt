package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.job.TestTaskTurnsBuilder.taskTurns;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.config.InfraWaitProperties;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.presence.SessionWakes;
import dev.jagt.orchestrator.service.session.LinkRefusals;
import dev.jagt.orchestrator.service.stop.StopDoors;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.turn.TurnDoors;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Wake;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReportEffectsTest {

  private final TaskStops stops = mock(TaskStops.class);
  private StopDoors stopDoors;
  private final LinkRefusals links = mock(LinkRefusals.class);
  private final FakeClock clock = new FakeClock();

  @TempDir private Path dir;

  private StateService state;
  private TaskStops realStops;
  private TurnDoors turns;
  private ReportEffects effects;
  private ReportEffects realEffects;

  private final AgentStatusMessage waits =
      new AgentStatusMessage("IN_PROGRESS", "db down: ping db.internal", "wait", null, Map.of());

  @BeforeEach
  void wireEffects() {
    state = stateService().withRoot(dir).build();
    realStops = taskStops().withRoot(dir).build(state, clock);
    StopDoors real = taskStops().withRoot(dir).doors(state, clock);
    stopDoors = new StopDoors(stops, real.endings(), real.lifts(), real.rounds(), real.owed());
    turns = new TurnDoors(taskTurns().build(state, clock), new TurnMarks(state));
    effects =
        new ReportEffects(
            new SessionWakes(state, turns.marks(), clock),
            turns,
            stopDoors,
            InfraWaitProperties.defaults(),
            links);
    realEffects =
        new ReportEffects(
            new SessionWakes(state, turns.marks(), clock),
            turns,
            taskStops().withRoot(dir).doors(state, clock),
            InfraWaitProperties.defaults(),
            links);
  }

  @Test
  void armsWakeFiveMinutesOutForTheTurnTheWaitClosed() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(w -> w.withTurn(new Turn("context", 4, "", 0, Map.of(), List.of()))));

    effects.after(waits, "ABC-42");

    Turn turn = state.task("ABC-42").orElseThrow().work().turnOrNone();
    assertThat(Wake.parse(turn.mark(Wake.MARK)))
        .contains(new Wake(4, clock.instant().plusSeconds(300).toEpochMilli(), ReportEffects.STEP));
  }

  @Test
  void armsTheNextWaitWhenTheSessionAnswersWaitOverWithWaitAgain() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(
                w -> w.withTurn(new Turn("wait-over", 4, "", 0, Map.of("waits", "1"), List.of()))));

    effects.after(waits, "ABC-42");

    Turn turn = state.task("ABC-42").orElseThrow().work().turnOrNone();
    assertThat(Wake.parse(turn.mark(Wake.MARK)).orElseThrow().at())
        .isEqualTo(clock.instant().plusSeconds(900).toEpochMilli());
    assertThat(turn.mark("waits")).isEqualTo("2");
  }

  @Test
  void owesTheWaitStopWithTheSessionsWordsOnceEveryWaitWasSpent() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(
                w -> w.withTurn(new Turn("wait-over", 4, "", 0, Map.of("waits", "3"), List.of()))));

    effects.after(waits, "ABC-42");

    assertThat(state.task("ABC-42").orElseThrow().standing().pendingStop())
        .extracting(TaskStop::trigger, TaskStop::evidence)
        .containsExactly(TaskStop.Trigger.WAIT, "db down: ping db.internal");
    verify(stops, never()).stop("ABC-42", TaskStop.Trigger.WAIT, "db down: ping db.internal");
  }

  @Test
  void owesTheMissStopForReplyNoCaseTakes() {
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());

    effects.refused("ABC-42", "no case for this step");

    assertThat(state.task("ABC-42").orElseThrow().standing().pendingStop())
        .extracting(TaskStop::trigger, TaskStop::evidence)
        .containsExactly(TaskStop.Trigger.MISS, "no case for this step");
    verify(stops, never()).stop("ABC-42", TaskStop.Trigger.MISS, "no case for this step");
  }

  @Test
  void armsNothingForReportThatIsNoWait() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(w -> w.withTurn(new Turn("context", 4, "", 0, Map.of(), List.of()))));

    effects.after(AgentStatusMessage.of("IN_PROGRESS", "working"), "ABC-42");

    assertThat(state.task("ABC-42").orElseThrow().work().turnOrNone().mark(Wake.MARK)).isNull();
    verify(stops, never()).stop("ABC-42", TaskStop.Trigger.WAIT, "working");
  }

  @Test
  void refusesWaitWhereNoWaitIsConfigured() {
    ReportEffects off =
        new ReportEffects(
            new SessionWakes(state, turns.marks(), clock),
            turns,
            stopDoors,
            new InfraWaitProperties(List.of()),
            links);

    MessageContext judged = off.judged(MessageContext.NONE);

    assertThat(waits.reportViolations(judged)).hasSize(1);
  }

  @Test
  void asksTheSessionAgainAtTheLastWaitOnceTheTaskStoppedAsWaiting() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(
                w -> w.withTurn(new Turn("wait-over", 4, "", 0, Map.of("waits", "3"), List.of()))));
    realEffects.after(waits, "ABC-42");

    Turn turn = state.task("ABC-42").orElseThrow().work().turnOrNone();
    assertThat(Wake.parse(turn.mark(Wake.MARK)))
        .contains(
            new Wake(4, clock.instant().plusSeconds(2700).toEpochMilli(), ReportEffects.STEP));
  }

  @Test
  void keepsTheWaitStopAndTheNextWakeDueWhenTheSessionWaitsAgain() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(
                w -> w.withTurn(new Turn("wait-over", 4, "", 0, Map.of("waits", "3"), List.of()))));
    realStops.stop("ABC-42", TaskStop.Trigger.WAIT, "db down: ping db.internal");
    realEffects.after(waits, "ABC-42");

    Turn turn = state.task("ABC-42").orElseThrow().work().turnOrNone();
    assertThat(realStops.stopped("ABC-42")).isTrue();
    assertThat(Wake.parse(turn.mark(Wake.MARK)))
        .contains(
            new Wake(4, clock.instant().plusSeconds(2700).toEpochMilli(), ReportEffects.STEP));
  }

  @Test
  void endsTheWaitStopWhenTheSessionReportsProgressWithoutWait() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(work ->
                work.withTurn(new Turn("wait-over", 4, "", 0, Map.of("waits", "3"), List.of()))));
    realStops.stop("ABC-42", TaskStop.Trigger.WAIT, "db down: ping db.internal");
    realEffects.after(AgentStatusMessage.of("IN_PROGRESS", "db is back"), "ABC-42");

    assertThat(realStops.stopped("ABC-42")).isFalse();
  }
}
