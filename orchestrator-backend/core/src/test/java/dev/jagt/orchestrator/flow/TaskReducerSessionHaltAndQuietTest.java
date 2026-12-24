package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.session.Liveness;
import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TaskReducerSessionHaltAndQuietTest {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  @ParameterizedTest
  @ValueSource(longs = {500, 1_000})
  void keepsHaltWhenCallIsNoNewerThanIt(long calledAt) {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState failed =
        REDUCER.turns().signed(task, new SessionSign.TurnFailed("overloaded"), 1_000);

    TaskState called = REDUCER.turns().signed(failed, new SessionSign.Called(), calledAt);

    assertThat(Liveness.phase(called.work().session())).isEqualTo(SessionPhase.FAILED);
  }

  @Test
  void dropsHaltWhenCallComesAfterIt() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState ended =
        REDUCER.turns().signed(task, new SessionSign.Ended("prompt_input_exit"), 1_000);

    TaskState called = REDUCER.turns().signed(ended, new SessionSign.Called(), 2_000);

    assertThat(Liveness.phase(called.work().session())).isEqualTo(SessionPhase.WORKING);
  }

  @Test
  void sessionThatOnlyRunsToolsIsNotQuietPastTheLimit() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState working = REDUCER.turns().signed(task, new SessionSign.WorkStarted(), 1_000);
    TaskState tooled = REDUCER.turns().signed(working, new SessionSign.ToolUsed(), 8_000);

    TaskState read =
        REDUCER
            .turns()
            .signed(
                tooled,
                new SessionSign.Read(Session.Window.State.UNREAD, 0, 0, 0, 5_000, null, null),
                9_000);

    assertThat(Liveness.phase(read.work().session())).isEqualTo(SessionPhase.WORKING);
    assertThat(read.work().session().quietSince()).isZero();
  }

  @ParameterizedTest
  @ValueSource(longs = {500, 1_000})
  void keepsHaltWhenToolUseIsNoNewerThanIt(long usedAt) {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState failed =
        REDUCER.turns().signed(task, new SessionSign.TurnFailed("overloaded"), 1_000);

    TaskState used = REDUCER.turns().signed(failed, new SessionSign.ToolUsed(), usedAt);

    assertThat(Liveness.phase(used.work().session())).isEqualTo(SessionPhase.FAILED);
  }

  @Test
  void dropsHaltWhenToolUseComesAfterIt() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState failed =
        REDUCER.turns().signed(task, new SessionSign.TurnFailed("overloaded"), 1_000);

    TaskState used = REDUCER.turns().signed(failed, new SessionSign.ToolUsed(), 2_000);

    assertThat(Liveness.phase(used.work().session())).isEqualTo(SessionPhase.WORKING);
  }

  @Test
  void toolUseIsNoReportOfTheTurn() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState working = REDUCER.turns().signed(task, new SessionSign.WorkStarted(), 1_000);

    TaskState used = REDUCER.turns().signed(working, new SessionSign.ToolUsed(), 2_000);

    assertThat(used.work().session().reportedAt()).isZero();
    assertThat(used.work().session().workStartedAt()).isEqualTo(1_000);
  }

  @Test
  void dropsHaltWhenWorkStartsInTheSameMillisecond() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState failed =
        REDUCER.turns().signed(task, new SessionSign.TurnFailed("overloaded"), 1_000);

    TaskState started = REDUCER.turns().signed(failed, new SessionSign.WorkStarted(), 1_000);

    assertThat(Liveness.phase(started.work().session())).isEqualTo(SessionPhase.WORKING);
  }

  @Test
  void goesQuietSinceTheTurnEndedWhenReadFindsNothingAfterItForLongerThanTheLimit() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState idle = REDUCER.turns().signed(task, new SessionSign.TurnEnded(null), 1_000);

    TaskState quiet =
        REDUCER
            .turns()
            .signed(
                idle,
                new SessionSign.Read(Session.Window.State.UNREAD, 0, 0, 0, 5_000, null, null),
                9_000);

    assertThat(Liveness.phase(quiet.work().session())).isEqualTo(SessionPhase.QUIET);
    assertThat(quiet.work().session().quietSince()).isEqualTo(1_000);
  }

  @Test
  void sessionStartedOverIsNotEndedByTheEndSignOfTheCliItReplaced() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState fresh = REDUCER.turns().sessionStartedOver(task);

    TaskState late = REDUCER.turns().signed(fresh, new SessionSign.Ended("exited"), 9_000);

    assertThat(Liveness.phase(late.work().session())).isNotEqualTo(SessionPhase.GONE);
  }

  @Test
  void sessionStartedOverIsNotQuietFromTheOldTranscriptBeforeItsFirstHook() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState fresh = REDUCER.turns().sessionStartedOver(task);

    TaskState first =
        REDUCER
            .turns()
            .signed(
                fresh,
                new SessionSign.Read(Session.Window.State.RUNNING, 0, 1_000, 0, 5_000, null, null),
                9_000);
    TaskState second =
        REDUCER
            .turns()
            .signed(
                first,
                new SessionSign.Read(Session.Window.State.RUNNING, 0, 1_000, 0, 5_000, null, null),
                12_000);
    TaskState third =
        REDUCER
            .turns()
            .signed(
                second,
                new SessionSign.Read(Session.Window.State.RUNNING, 0, 1_000, 0, 5_000, null, null),
                14_000);

    assertThat(first.work().session().quietSince()).isZero();
    assertThat(second.work().session().quietSince()).isZero();
    assertThat(third.work().session().quietSince()).isEqualTo(9_000);
  }
}
