package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.StepBeat;
import java.util.List;
import java.util.Optional;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class SessionTurnBeatProperties {

  private static final String SESSION_TURN = new ProgressStep.SessionTurn().id();
  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  @Property
  void sessionsOwnReportsAndSignsNeverEarnTheSilentChainBack(
      @ForAll("tasks") TaskState start, @ForAll("sessionMoves") List<TaskMove> moves) {
    TaskState silent =
        start.withStanding(s -> s.withBeat(SESSION_TURN, new StepBeat(0, 0, 2, 0, "0")));
    assertThat(
            moves.stream()
                .reduce(
                    silent,
                    SessionTurnBeatProperties::stepAssertingAttemptsKept,
                    (_, right) -> right))
        .isNotNull();
  }

  private static TaskState stepAssertingAttemptsKept(TaskState task, TaskMove move) {
    TaskState reported = REDUCER.reduce(task, move, "step", true, 1_000);
    TaskState next = REDUCER.turns().signed(reported, new SessionSign.WorkStarted(), 1_000);
    boolean movedOn =
        next.standing().status() != task.standing().status()
            || (task.work().stop() != null && next.work().stop() == null);
    Optional.of(next)
        .filter(_ -> !movedOn)
        .ifPresent(kept ->
            assertThat(attempts(kept)).as("after %s", move).isGreaterThanOrEqualTo(attempts(task)));
    return next;
  }

  private static int attempts(TaskState task) {
    StepBeat beat = task.standing().beats().get(SESSION_TURN);
    return beat == null ? 0 : beat.attempts();
  }

  @Provide
  Arbitrary<TaskState> tasks() {
    return TaskReducerArbitraries.tasks();
  }

  @Provide
  Arbitrary<List<TaskMove>> sessionMoves() {
    Arbitrary<TaskMove> reported =
        Arbitraries.of(TaskStatus.class)
            .flatMap(
                to -> Arbitraries.of(true, false).map(owed -> new TaskMove.Reported(to, owed)));
    Arbitrary<TaskMove> said = Arbitraries.of(AgentReport.class).map(TaskMove.Said::new);
    Arbitrary<TaskMove> stamped = Arbitraries.of(AgentReport.class).map(TaskMove.Stamped::new);
    return Arbitraries.oneOf(reported, said, stamped).list().ofMaxSize(20);
  }
}
