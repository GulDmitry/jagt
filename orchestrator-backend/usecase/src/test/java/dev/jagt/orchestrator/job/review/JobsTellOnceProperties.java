package dev.jagt.orchestrator.job.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.verdict.MasterRuling;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.Example;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.lifecycle.BeforeTry;

class JobsTellOnceProperties {

  private final FakeSweepKind sweepKind = new FakeSweepKind();
  private final ReviewSweepService sweeps = mock(ReviewSweepService.class);
  private final MasterRuling ruling = mock(MasterRuling.class);
  private final CommandService commands = mock(CommandService.class);

  @BeforeTry
  void sweepsAnswerTheKindTheScriptSet() {
    when(sweeps.sweep(anyString())).thenAnswer(_ -> new SweepResult(sweepKind.kind(), ""));
  }

  @Example
  void everyJobTellsWhereItsFactsChange() {
    try (FakeJobWorld world =
        new FakeJobWorld(
            new FakeJobStart(TaskStatus.CI_POLLING, 10, TaskStatus.IN_PROGRESS),
            sweepKind,
            sweeps,
            ruling,
            commands)) {
      world.run(
          List.of(
              FakeJobStep.POINT_WATCH,
              FakeJobStep.YOUR_MOVE,
              FakeJobStep.ASK,
              FakeJobStep.YOUR_MOVE,
              FakeJobStep.MINUTE,
              FakeJobStep.YOUR_MOVE,
              FakeJobStep.MASTER_REVIEW,
              FakeJobStep.CONFLICT,
              FakeJobStep.CONFLICT_HAND,
              FakeJobStep.DAY,
              FakeJobStep.CONFLICT_HAND,
              FakeJobStep.AUTO_REVIEW,
              FakeJobStep.POINT_WATCH,
              FakeJobStep.OPEN_TURN,
              FakeJobStep.SESSION_WRITES,
              FakeJobStep.RESTART,
              FakeJobStep.RESTART_ASK));

      assertThat(world.sent())
          .extracting(FakeJobTold::point)
          .contains(
              "your-move", "master-review", "conflict-stalled", "auto-review", "deploy-conflict");
      assertThat(world.said()).extracting(FakeJobSaid::task).contains("ABC-3", "ABC-4");
    }
  }

  @Property
  void eachPointIsToldOncePerChangeOfItsFacts(
      @ForAll("starts") FakeJobStart start, @ForAll("scripts") List<FakeJobStep> script) {
    try (FakeJobWorld world = new FakeJobWorld(start, sweepKind, sweeps, ruling, commands)) {
      world.run(script);

      Map<FakeJobTold, Long> timesSent =
          world.sent().stream().collect(Collectors.groupingBy(sent -> sent, Collectors.counting()));
      assertThat(timesSent.values())
          .as("%s then %s told %s", start, script, timesSent)
          .allMatch(times -> times == 1);
    }
  }

  @Property
  void sessionIsToldAtMostOncePerStartAndChange(
      @ForAll("starts") FakeJobStart start, @ForAll("scripts") List<FakeJobStep> script) {
    try (FakeJobWorld world = new FakeJobWorld(start, sweepKind, sweeps, ruling, commands)) {
      world.run(script);

      Map<FakeJobSaid, Long> timesSaid =
          world.said().stream().collect(Collectors.groupingBy(said -> said, Collectors.counting()));
      assertThat(timesSaid.values())
          .as("%s then %s said %s", start, script, timesSaid)
          .allMatch(times -> times == 1);
    }
  }

  @Property
  void theSameScriptTellsTheSameMessages(
      @ForAll("starts") FakeJobStart start, @ForAll("scripts") List<FakeJobStep> script) {
    List<FakeJobTold> told;
    try (FakeJobWorld first = new FakeJobWorld(start, sweepKind, sweeps, ruling, commands)) {
      first.run(script);
      told = first.sent();
    }
    try (FakeJobWorld second = new FakeJobWorld(start, sweepKind, sweeps, ruling, commands)) {
      second.run(script);

      assertThat(second.sent()).as("%s then %s", start, script).isEqualTo(told);
    }
  }

  @Provide
  Arbitrary<FakeJobStart> starts() {
    return Combinators.combine(
            Arbitraries.of(TaskStatus.values()),
            Arbitraries.longs().between(0, 1_500),
            Arbitraries.of(TaskStatus.values()))
        .as(FakeJobStart::new);
  }

  @Provide
  Arbitrary<List<FakeJobStep>> scripts() {
    return Arbitraries.of(FakeJobStep.values()).list().ofMinSize(1).ofMaxSize(40);
  }
}
