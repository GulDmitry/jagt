package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.session.Liveness;
import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import java.util.Objects;
import org.junit.jupiter.api.Test;

class TaskReducerSessionReadsTest {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  @Test
  void staysIdleWhenReadFindsTheTurnEndWithinTheLimit() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState idle = REDUCER.turns().signed(task, new SessionSign.TurnEnded(null), 1_000);

    TaskState read =
        REDUCER
            .turns()
            .signed(
                idle,
                new SessionSign.Read(Session.Window.State.UNREAD, 0, 0, 0, 5_000, null, null),
                4_000);

    assertThat(Liveness.phase(read.work().session())).isEqualTo(SessionPhase.IDLE);
  }

  @Test
  void staysIdleAndGoesQuietSinceTheTurnEndedWhenTheWindowOnlyRepaintedAfterIt() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState idle = REDUCER.turns().signed(task, new SessionSign.TurnEnded(null), 1_000);

    TaskState quiet =
        REDUCER
            .turns()
            .signed(
                idle,
                new SessionSign.Read(Session.Window.State.RUNNING, 2_000, 0, 0, 5_000, null, null),
                9_000);

    assertThat(Objects.requireNonNull(quiet.work().session().halt()).kind())
        .isEqualTo(Session.Halt.Kind.IDLE);
    assertThat(quiet.work().session().quietSince()).isEqualTo(1_000);
  }

  @Test
  void goesQuietSinceTheLogWriteWhenTheWindowOnlyRepaintedAfterLogWriteDroppedTheTurnEnd() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState idle = REDUCER.turns().signed(task, new SessionSign.TurnEnded(null), 1_000);

    TaskState quiet =
        REDUCER
            .turns()
            .signed(
                idle,
                new SessionSign.Read(
                    Session.Window.State.RUNNING, 8_000, 1_500, 0, 5_000, null, null),
                9_000);

    assertThat(quiet.work().session().quietSince()).isEqualTo(1_500);
  }

  @Test
  void staysWorkingWhenTheWindowPrintedRecentlyAndNoTurnEverEnded() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState working = REDUCER.turns().signed(task, new SessionSign.WorkStarted(), 1_000);

    TaskState read =
        REDUCER
            .turns()
            .signed(
                working,
                new SessionSign.Read(Session.Window.State.RUNNING, 8_000, 0, 0, 5_000, null, null),
                9_000);

    assertThat(read.work().session().quietSince()).isZero();
  }

  @Test
  void endsAnEndedSessionWhenLaterReadFindsItsAgentProcessRunning() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState ended = REDUCER.turns().signed(task, new SessionSign.Ended("boom"), 1_000);

    TaskState read =
        REDUCER
            .turns()
            .signed(
                ended,
                new SessionSign.Read(Session.Window.State.RUNNING, 8_000, 0, 0, 5_000, null, null),
                9_000);

    assertThat(Liveness.phase(read.work().session())).isNotEqualTo(SessionPhase.GONE);
  }

  @Test
  void endsGoneSessionReadSetWhenLaterReadFindsItsAgentProcessRunning() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState gone =
        REDUCER
            .turns()
            .signed(
                task,
                new SessionSign.Read(Session.Window.State.MISSING, 0, 0, 0, 5_000, null, null),
                2_000);

    TaskState read =
        REDUCER
            .turns()
            .signed(
                gone,
                new SessionSign.Read(Session.Window.State.RUNNING, 0, 0, 0, 5_000, null, null),
                3_000);

    assertThat(Liveness.phase(read.work().session())).isNotEqualTo(SessionPhase.GONE);
  }

  @Test
  void keepsFailedSessionFailedWhenLaterReadFindsItsAgentProcessRunning() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState failed =
        REDUCER.turns().signed(task, new SessionSign.TurnFailed("overloaded"), 1_000);

    TaskState read =
        REDUCER
            .turns()
            .signed(
                failed,
                new SessionSign.Read(Session.Window.State.RUNNING, 0, 0, 0, 5_000, null, null),
                3_000);

    assertThat(Liveness.phase(read.work().session())).isEqualTo(SessionPhase.FAILED);
  }

  @Test
  void endsFailureWhenTheSessionsLogGrewAfterIt() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState failed =
        REDUCER.turns().signed(task, new SessionSign.TurnFailed("overloaded"), 1_000);

    TaskState read =
        REDUCER
            .turns()
            .signed(
                failed,
                new SessionSign.Read(Session.Window.State.UNREAD, 0, 2_000, 0, 5_000, null, null),
                3_000);

    assertThat(Liveness.phase(read.work().session())).isEqualTo(SessionPhase.WORKING);
  }

  @Test
  void endsTheSessionWithWhatItPrintedWhenReadFindsItsWindowHoldingNoAgent() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();

    TaskState read =
        REDUCER
            .turns()
            .signed(
                task,
                new SessionSign.Read(
                    Session.Window.State.DEAD_SHELL, 0, 0, 0, 5_000, "Error: bad config", null),
                9_000);

    assertThat(Liveness.phase(read.work().session())).isEqualTo(SessionPhase.GONE);
    assertThat(Objects.requireNonNull(read.work().session().halt()).cause())
        .isEqualTo("Error: bad config");
  }

  @Test
  void keepsTheCauseAnEndedSessionGaveWhenReadFindsItsWindowGone() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState ended = REDUCER.turns().signed(task, new SessionSign.Ended("boom"), 8_000);

    TaskState read =
        REDUCER
            .turns()
            .signed(
                ended,
                new SessionSign.Read(Session.Window.State.MISSING, 0, 0, 0, 5_000, null, null),
                9_000);

    assertThat(read.work().session().halt()).isEqualTo(ended.work().session().halt());
  }
}
