package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.session.Liveness;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import java.util.stream.IntStream;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class TaskReducerSessionPhaseProperties {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  private static final Generation REPLACED = new Generation(Generation.Kind.SESSION_START, "99");

  @Property
  void phaseIsAFunctionOfTheSignsWhereverSignsOfAReplacedSessionLand(
      @ForAll("signs") List<SessionSign> signs, @ForAll("signs") List<SessionSign> replaced) {
    TaskState start =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .ticket(tb -> tb.alias("ABC-42"))
            .build();

    TaskState clean =
        IntStream.range(0, signs.size())
            .boxed()
            .reduce(
                start,
                (held, at) -> REDUCER.turns().signed(held, signs.get(at), 1_000L * (at + 1)),
                (_, right) -> right);
    TaskState noisy =
        IntStream.range(0, signs.size())
            .boxed()
            .reduce(
                start,
                (held, at) ->
                    REDUCER
                        .turns()
                        .signed(
                            REDUCER
                                .turns()
                                .signed(
                                    held,
                                    REPLACED,
                                    replaced.get(at % replaced.size()),
                                    1_000L * (at + 1)),
                            signs.get(at),
                            1_000L * (at + 1)),
                (_, right) -> right);

    assertThat(noisy.work().session()).isEqualTo(clean.work().session());
    assertThat(Liveness.phase(noisy.work().session()))
        .isEqualTo(Liveness.phase(clean.work().session()));
  }

  @Provide
  Arbitrary<List<SessionSign>> signs() {
    return Arbitraries.<SessionSign>of(
            new SessionSign.WorkStarted(),
            new SessionSign.Called(),
            new SessionSign.ToolUsed(),
            new SessionSign.TurnEnded(null),
            new SessionSign.TurnFailed("overloaded"),
            new SessionSign.Ended("exit"),
            new SessionSign.Restarted(null))
        .list()
        .ofMinSize(1)
        .ofMaxSize(8);
  }
}
