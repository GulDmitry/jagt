package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class TaskReducerReplayProperties {

  private static final TaskChart CHART = new TaskChart(Composition.builtIn());

  @Property
  void theJournalOfARunReplayedFromTheTasksBirthEqualsTheStoredTask(
      @ForAll("births") TaskState birth, @ForAll("runs") List<TaskMove> run) {
    List<AppliedMove> journal = new ArrayList<>();
    Reduction live =
        new Reduction(CHART, new ReducerOutlets(_ -> {}, _ -> {}, _ -> {}, journal::add));
    Reduction replay = new Reduction(CHART, new ReducerOutlets(_ -> {}, _ -> {}, _ -> {}, _ -> {}));

    TaskState stored =
        run.stream()
            .reduce(birth, (task, move) -> live.step(task, move, 1_000), (_, right) -> right);
    TaskState replayed =
        journal.stream()
            .reduce(
                birth,
                (task, line) -> replay.step(task, line.move(), line.at()),
                (_, right) -> right);

    assertThat(replayed).isEqualTo(stored);
  }

  @Provide
  Arbitrary<TaskState> births() {
    return TaskReducerArbitraries.tasks();
  }

  @Provide
  Arbitrary<List<TaskMove>> runs() {
    Arbitrary<List<TaskMove>> bookkeeping =
        Arbitraries.<TaskMove>of(
                new TaskMove.Marked("ship", "d1"),
                new TaskMove.Unmarked("ship"),
                new TaskMove.ShipTreeKept("d2"),
                new TaskMove.Refused(RefusalKind.SESSION_LINE, 2),
                new TaskMove.UnreadCleared(),
                new TaskMove.FreshStartsSet(1, 500),
                new TaskMove.BaseBranchSet("ABC-41"),
                new TaskMove.UnverifiedAdded(List.of("lint")),
                new TaskMove.PolledAt(700))
            .list()
            .ofMaxSize(10);
    return Combinators.combine(bookkeeping, TaskReducerArbitraries.moves(), bookkeeping)
        .as((before, chart, after) ->
            Stream.of(before, chart, after).flatMap(List::stream).toList());
  }
}
