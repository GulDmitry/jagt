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

final class FakeJobSteps {

  private final FakeJobTimeline timeline;
  private final FakeClock clock;
  private final FakeSweepKind sweep;
  private final FakeJobChanges changes;
  private final Map<FakeJobStep, Runnable> actions = new EnumMap<>(FakeJobStep.class);

  FakeJobSteps(
      FakeJobTimeline timeline,
      FakeJobWiring wiring,
      FakeJobStage stage,
      FakeClock clock,
      FakeSweepKind sweep) {
    this.timeline = timeline;
    this.clock = clock;
    this.sweep = sweep;
    this.changes = new FakeJobChanges(timeline, stage, clock);
    actions.putAll(jobSteps());
    actions.putAll(changeSteps());
    actions.putAll(clockSteps(wiring, stage));
  }

  void run(FakeJobStep step) {
    timeline.getJobs().alive().run();
    Objects.requireNonNull(actions.get(step)).run();
  }

  private StateService state() {
    return timeline.getJobs().state();
  }

  private Map<FakeJobStep, Runnable> jobSteps() {
    return Map.ofEntries(
        Map.entry(FakeJobStep.AUTO_REVIEW, () -> timeline.getJobs().review().run()),
        Map.entry(FakeJobStep.YOUR_MOVE, () -> timeline.getJobs().yourMove().run()),
        Map.entry(FakeJobStep.POINT_WATCH, () -> timeline.getJobs().points().sweep()),
        Map.entry(FakeJobStep.RESTART_ASK, () -> changes.askAfterStart(state())),
        Map.entry(FakeJobStep.MASTER_REVIEW, () -> timeline.getJobs().master().run()),
        Map.entry(FakeJobStep.CONFLICT_HAND, () -> changes.handConflict(state())),
        Map.entry(FakeJobStep.SESSION_WRITES, changes::touchSessionLog),
        Map.entry(FakeJobStep.SWEEP_PENDING, () -> sweep.answers(SweepResult.Kind.PENDING)),
        Map.entry(FakeJobStep.SWEEP_UNREADABLE, () -> sweep.answers(SweepResult.Kind.UNREADABLE)),
        Map.entry(FakeJobStep.SWEEP_GONE, () -> sweep.answers(SweepResult.Kind.GONE)),
        Map.entry(FakeJobStep.SWEEP_UNCHANGED, () -> sweep.answers(SweepResult.Kind.UNCHANGED)));
  }

  private Map<FakeJobStep, Runnable> changeSteps() {
    return Map.ofEntries(
        Map.entry(FakeJobStep.CONFLICT_EDIT, timeline::edited),
        Map.entry(
            FakeJobStep.ROUND_BACK, () -> timeline.changed(() -> changes.handedBack(state()))),
        Map.entry(FakeJobStep.OPEN_TURN, () -> changes.openTurn(state())),
        Map.entry(
            FakeJobStep.NEW_ROUND,
            () ->
                timeline.changed(() ->
                    state()
                        .updateTask(
                            "ABC-1", task -> task.withReviewRound("http://mr/1", clock.millis())))),
        Map.entry(
            FakeJobStep.CONFLICT,
            () ->
                timeline.changed(() ->
                    state().updateTask("ABC-3", task -> changes.conflictOpened(state(), task)))),
        Map.entry(
            FakeJobStep.ASK,
            () ->
                timeline.changed(() ->
                    state()
                        .updateTask(
                            "ABC-2",
                            task -> task.withStanding(s -> s.withReport(AgentReport.QUESTION))))),
        Map.entry(
            FakeJobStep.ANSWER,
            () ->
                timeline.changed(() ->
                    state()
                        .updateTask(
                            "ABC-2",
                            task -> task.withStanding(s -> s.withReport(AgentReport.PLAIN))))),
        Map.entry(FakeJobStep.WORKED, () -> timeline.changed(() -> changes.worked(state()))));
  }

  private Map<FakeJobStep, Runnable> clockSteps(FakeJobWiring wiring, FakeJobStage stage) {
    return Map.ofEntries(
        Map.entry(FakeJobStep.SECOND, () -> clock.advance(Duration.ofSeconds(7))),
        Map.entry(FakeJobStep.MINUTE, () -> clock.advance(Duration.ofMinutes(3))),
        Map.entry(FakeJobStep.HOUR, () -> clock.advance(Duration.ofHours(5))),
        Map.entry(FakeJobStep.DAY, () -> clock.advance(Duration.ofHours(25))),
        Map.entry(
            FakeJobStep.RESTART,
            () -> {
              clock.advance(Duration.ofSeconds(90));
              timeline.restarted(wiring.rebuilt(stateService().withRoot(stage.root()).build()));
            }));
  }
}
