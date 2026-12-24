package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import dev.jagt.orchestrator.task.ticket.TrackerEvent;
import dev.jagt.orchestrator.task.ticket.TrackerPost;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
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
  void theJournalOfRunReplayedFromTheTasksBirthEqualsTheStoredTask(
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
                new Bookkeeping.Marked("ship", "d1"),
                new Bookkeeping.Unmarked("ship"),
                new Bookkeeping.ShipTreeKept("d2"),
                new Bookkeeping.Refused(RefusalKind.SESSION_LINE, 2),
                new Bookkeeping.UnreadCleared(),
                new Bookkeeping.FreshStartsSet(1, 500),
                new Bookkeeping.BaseBranchSet("ABC-41"),
                new Bookkeeping.UnverifiedAdded(List.of("lint")),
                new Bookkeeping.TrackerPostKept(
                    new TrackerPost(
                        TrackerEvent.TAKEN,
                        TrackerPost.State.DRAFT,
                        new TrackerWrite("In Progress", "taken"))),
                new Bookkeeping.TrackerPostMoved(TrackerEvent.TAKEN, TrackerPost.State.POSTED),
                new Bookkeeping.WithholdingSet("deploy", true),
                new Bookkeeping.PolledAt(700))
            .list()
            .ofMaxSize(10);
    return Combinators.combine(bookkeeping, TaskReducerArbitraries.moves(), bookkeeping)
        .as((before, chart, after) ->
            Stream.of(before, chart, after).flatMap(List::stream).toList());
  }
}
