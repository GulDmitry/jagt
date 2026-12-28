package dev.jagt.orchestrator.job.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.verdict.Acted;
import dev.jagt.orchestrator.job.verdict.MasterRuling;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Writing;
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

  private final JobSweepKindModel sweepKind = new JobSweepKindModel();
  private final ReviewSweepService sweeps = mock(ReviewSweepService.class);
  private final MasterRuling ruling = mock(MasterRuling.class);
  private final CommandService commands = mock(CommandService.class);

  @BeforeTry
  void sweepsAnswerTheKindTheScriptSet() {
    when(sweeps.sweep(anyString())).thenAnswer(_ -> new SweepResult(sweepKind.kind(), ""));
    when(ruling.act(anyString(), any(), any(), any()))
        .thenReturn(new Acted(false, new Writing.Written()));
  }

  @Example
  void everyJobTellsWhereItsFactsChange() {
    try (JobWorldModel world =
        new JobWorldModel(
            new JobStartModel(TaskStatus.CI_POLLING, 10, TaskStatus.IN_PROGRESS),
            sweepKind,
            sweeps,
            ruling,
            commands)) {
      world.run(
          List.of(
              JobStepModel.POINT_WATCH,
              JobStepModel.YOUR_MOVE,
              JobStepModel.ASK,
              JobStepModel.YOUR_MOVE,
              JobStepModel.MINUTE,
              JobStepModel.YOUR_MOVE,
              JobStepModel.MASTER_REVIEW,
              JobStepModel.CONFLICT,
              JobStepModel.CONFLICT_HAND,
              JobStepModel.DAY,
              JobStepModel.CONFLICT_HAND,
              JobStepModel.AUTO_REVIEW,
              JobStepModel.POINT_WATCH,
              JobStepModel.OPEN_TURN,
              JobStepModel.SESSION_WRITES,
              JobStepModel.RESTART,
              JobStepModel.RESTART_ASK));

      assertThat(world.sent())
          .extracting(JobToldModel::point)
          .contains(
              "your-move", "master-review", "conflict-stalled", "auto-review", "deploy-conflict");
      assertThat(world.said()).extracting(JobSaidModel::task).contains("ABC-3", "ABC-4");
    }
  }

  @Example
  void aWaitStillYoursIsRemindedOnceEachHourAndNeverTwiceInOne() {
    try (JobWorldModel world =
        new JobWorldModel(
            new JobStartModel(TaskStatus.NEW, 0, TaskStatus.NEW),
            sweepKind,
            sweeps,
            ruling,
            commands)) {
      world.run(
          List.of(
              JobStepModel.YOUR_MOVE,
              JobStepModel.ASK,
              JobStepModel.YOUR_MOVE,
              JobStepModel.MINUTE,
              JobStepModel.YOUR_MOVE,
              JobStepModel.DAY,
              JobStepModel.YOUR_MOVE,
              JobStepModel.YOUR_MOVE,
              JobStepModel.DAY,
              JobStepModel.YOUR_MOVE));

      assertThat(world.sent()).extracting(JobToldModel::point).containsOnly("your-move");
      assertThat(world.sent()).extracting(JobToldModel::reminderHour).doesNotHaveDuplicates();
      assertThat(world.sent()).hasSize(3);
    }
  }

  @Property
  void eachPointIsToldOncePerChangeOfItsFacts(
      @ForAll("starts") JobStartModel start, @ForAll("scripts") List<JobStepModel> script) {
    try (JobWorldModel world = new JobWorldModel(start, sweepKind, sweeps, ruling, commands)) {
      world.run(script);

      Map<JobToldModel, Long> timesSent =
          world.sent().stream().collect(Collectors.groupingBy(sent -> sent, Collectors.counting()));
      assertThat(timesSent.values())
          .as("%s then %s told %s", start, script, timesSent)
          .allMatch(times -> times == 1);
    }
  }

  @Property
  void sessionIsToldAtMostOncePerStartAndChange(
      @ForAll("starts") JobStartModel start, @ForAll("scripts") List<JobStepModel> script) {
    try (JobWorldModel world = new JobWorldModel(start, sweepKind, sweeps, ruling, commands)) {
      world.run(script);

      Map<JobSaidModel, Long> timesSaid =
          world.said().stream().collect(Collectors.groupingBy(said -> said, Collectors.counting()));
      assertThat(timesSaid.values())
          .as("%s then %s said %s", start, script, timesSaid)
          .allMatch(times -> times == 1);
    }
  }

  @Property
  void theSameScriptTellsTheSameMessages(
      @ForAll("starts") JobStartModel start, @ForAll("scripts") List<JobStepModel> script) {
    List<JobToldModel> told;
    try (JobWorldModel first = new JobWorldModel(start, sweepKind, sweeps, ruling, commands)) {
      first.run(script);
      told = first.sent();
    }
    try (JobWorldModel second = new JobWorldModel(start, sweepKind, sweeps, ruling, commands)) {
      second.run(script);

      assertThat(second.sent()).as("%s then %s", start, script).isEqualTo(told);
    }
  }

  @Provide
  Arbitrary<JobStartModel> starts() {
    return Combinators.combine(
            Arbitraries.of(TaskStatus.values()),
            Arbitraries.longs().between(0, 1_500),
            Arbitraries.of(TaskStatus.values()))
        .as(JobStartModel::new);
  }

  @Provide
  Arbitrary<List<JobStepModel>> scripts() {
    return Arbitraries.of(JobStepModel.values()).list().ofMinSize(1).ofMaxSize(40);
  }
}
