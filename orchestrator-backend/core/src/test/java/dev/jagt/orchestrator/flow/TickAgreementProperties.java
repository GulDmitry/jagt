package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.RegionIds.LIFECYCLE;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.statechart.Configuration;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.GenerationMode;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.statistics.Statistics;

class TickAgreementProperties {

  private final TaskChart chart = new TaskChart(Composition.builtIn());

  private final Reconciler reconciler =
      new Reconciler(chart, Arbiter.Profile.OFF, Budgets.uniform(Duration.ofMinutes(1)));

  private final TaskReducer reducer = new TaskReducer(chart, _ -> {}, _ -> {}, _ -> {}, _ -> {});

  @Property(generation = GenerationMode.EXHAUSTIVE, tries = 500)
  void reducerTickAndReconcilerLandOnOneStatusWhereBothLand(@ForAll("tasks") TaskState task) {
    Stored stored = Stored.of(chart, task);
    Optional<TaskStatus> decided =
        reconciler.decide(stored, 0) instanceof Decision.Land land
                && land.move() instanceof TaskMove.Ticked tick
            ? Optional.of(landedOn(stored.chart(), tick))
            : Optional.empty();
    TaskState ticked = reducer.standing().ticked(task, 60_000, () -> false, _ -> null, 0);
    Optional<TaskStatus> reduced =
        ticked.equals(task) ? Optional.empty() : Optional.of(ticked.standing().status());
    boolean both = decided.isPresent() && reduced.isPresent();
    Statistics.collect(both);
    Statistics.coverage(coverage -> coverage.check(true).count(count -> count > 0));

    assertThat(decided.filter(_ -> reduced.isPresent()))
        .isEqualTo(reduced.filter(_ -> decided.isPresent()));
  }

  private TaskStatus landedOn(Configuration at, TaskMove.Ticked tick) {
    return chart
        .chart()
        .step(at, ChartFacts.ticked(false, Map.of(), tick), tick)
        .configuration()
        .get(LIFECYCLE);
  }

  @Provide
  Arbitrary<TaskState> tasks() {
    return Combinators.combine(
            Arbitraries.of(TaskStatus.class),
            Arbitraries.of("success", "failed", "running", ""),
            Arbitraries.of("aaa", "bbb"),
            Arbitraries.integers().between(0, 1),
            Arbitraries.of(true, false))
        .as((status, pipeline, head, unresolved, approved) ->
            TaskStateBuilder.of("proj", "/wt", status)
                .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
                .round(rb -> rb.approved(approved))
                .build()
                .withChecks(c ->
                    c.withHead(head).withUnresolvedThreads(unresolved).toBuilder()
                        .pipelineStatus(pipeline.isEmpty() ? null : pipeline)
                        .checksTip("aaa")
                        .build()));
  }
}
