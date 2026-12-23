package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeClock;
import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

final class JobStepsModel {

  private final JobTimelineModel timeline;
  private final FakeClock clock;
  private final JobSweepKindModel sweep;
  private final JobChangesModel changes;
  private final Map<JobStepModel, Runnable> actions = new EnumMap<>(JobStepModel.class);

  JobStepsModel(
      JobTimelineModel timeline,
      JobWiringModel wiring,
      JobStageModel stage,
      FakeClock clock,
      JobSweepKindModel sweep) {
    this.timeline = timeline;
    this.clock = clock;
    this.sweep = sweep;
    this.changes = new JobChangesModel(timeline, stage, clock);
    actions.putAll(jobSteps());
    actions.putAll(changeSteps());
    actions.putAll(clockSteps(wiring, stage));
  }

  void run(JobStepModel step) {
    timeline.getJobs().alive().run();
    Objects.requireNonNull(actions.get(step)).run();
  }

  private StateService state() {
    return timeline.getJobs().state();
  }

  private Map<JobStepModel, Runnable> jobSteps() {
    return Map.ofEntries(
        Map.entry(JobStepModel.AUTO_REVIEW, () -> timeline.getJobs().review().run()),
        Map.entry(JobStepModel.YOUR_MOVE, () -> timeline.getJobs().yourMove().run()),
        Map.entry(JobStepModel.POINT_WATCH, () -> timeline.getJobs().points().sweep()),
        Map.entry(JobStepModel.RESTART_ASK, () -> changes.askAfterStart(state())),
        Map.entry(JobStepModel.MASTER_REVIEW, () -> timeline.getJobs().master().run()),
        Map.entry(JobStepModel.CONFLICT_HAND, () -> changes.handConflict(state())),
        Map.entry(JobStepModel.SESSION_WRITES, changes::touchSessionLog),
        Map.entry(JobStepModel.SWEEP_PENDING, () -> sweep.answers(SweepResult.Kind.PENDING)),
        Map.entry(JobStepModel.SWEEP_UNREADABLE, () -> sweep.answers(SweepResult.Kind.UNREADABLE)),
        Map.entry(JobStepModel.SWEEP_GONE, () -> sweep.answers(SweepResult.Kind.GONE)),
        Map.entry(JobStepModel.SWEEP_UNCHANGED, () -> sweep.answers(SweepResult.Kind.UNCHANGED)));
  }

  private Map<JobStepModel, Runnable> changeSteps() {
    return Map.ofEntries(
        Map.entry(JobStepModel.CONFLICT_EDIT, timeline::edited),
        Map.entry(
            JobStepModel.ROUND_BACK, () -> timeline.changed(() -> changes.handedBack(state()))),
        Map.entry(JobStepModel.OPEN_TURN, () -> changes.openTurn(state())),
        Map.entry(
            JobStepModel.NEW_ROUND,
            () ->
                timeline.changed(() ->
                    state()
                        .updateTask(
                            "ABC-1",
                            task ->
                                task.withRequests(
                                    r -> r.withReviewRound("http://mr/1", clock.millis()))))),
        Map.entry(
            JobStepModel.CONFLICT,
            () ->
                timeline.changed(() ->
                    state().updateTask("ABC-3", task -> changes.conflictOpened(state(), task)))),
        Map.entry(
            JobStepModel.ASK,
            () ->
                timeline.changed(() ->
                    state()
                        .updateTask(
                            "ABC-2",
                            task -> task.withStanding(s -> s.withReport(AgentReport.QUESTION))))),
        Map.entry(
            JobStepModel.ANSWER,
            () ->
                timeline.changed(() ->
                    state()
                        .updateTask(
                            "ABC-2",
                            task -> task.withStanding(s -> s.withReport(AgentReport.PLAIN))))),
        Map.entry(JobStepModel.WORKED, () -> timeline.changed(() -> changes.worked(state()))));
  }

  private Map<JobStepModel, Runnable> clockSteps(JobWiringModel wiring, JobStageModel stage) {
    return Map.ofEntries(
        Map.entry(JobStepModel.SECOND, () -> clock.advance(Duration.ofSeconds(7))),
        Map.entry(JobStepModel.MINUTE, () -> clock.advance(Duration.ofMinutes(3))),
        Map.entry(JobStepModel.HOUR, () -> clock.advance(Duration.ofHours(5))),
        Map.entry(JobStepModel.DAY, () -> clock.advance(Duration.ofHours(25))),
        Map.entry(
            JobStepModel.RESTART,
            () -> {
              clock.advance(Duration.ofSeconds(90));
              timeline.restarted(wiring.rebuilt(stateService().withRoot(stage.root()).build()));
            }));
  }
}
