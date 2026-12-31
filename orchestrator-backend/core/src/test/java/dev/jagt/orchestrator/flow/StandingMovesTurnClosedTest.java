package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class StandingMovesTurnClosedTest {

  private final List<AppliedMove> journal = new ArrayList<>();
  private final TaskReducer reducer =
      new TaskReducer(
          new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, journal::add);

  @ParameterizedTest
  @CsvSource({"2, 0", "0, 1"})
  @Tag("scenario:task-flow/a-session-goes-silent-after-a-retry-or-ends-its-turn-unshipped")
  void journalsTurnClosedOnlyWhereStatusLandsWhenTwoTicksRun(int unresolved, int journalled) {
    TaskState silent =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
            .build()
            .withChecks(c ->
                c.toBuilder()
                    .pipelineStatus("success")
                    .checksTip("aaa")
                    .headTip("aaa")
                    .unresolvedThreads(unresolved)
                    .build())
            .withWork(w ->
                w.withTurn(Turn.none().relayed("answer", "retry the failed job", "", 1_000_000)))
            .withWork(w ->
                w.withSession(
                    Session.defaults()
                        .withMovedAt(1_001_000)
                        .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 1_002_000, null))));

    TaskState first = reducer.standing().ticked(silent, 60_000, () -> false, _ -> null, 1_003_000);
    reducer.standing().ticked(first, 60_000, () -> false, _ -> null, 1_008_000);

    assertThat(journal.stream().map(AppliedMove::move).filter(new TaskMove.TurnClosed()::equals))
        .hasSize(journalled);
  }
}
