package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.job.review.TestAutoReviewSchedulerBuilder.autoReviewScheduler;
import static dev.jagt.orchestrator.job.review.TestYourMoveJobBuilder.yourMoveJob;
import static dev.jagt.orchestrator.notify.TestPointWatchBuilder.pointWatch;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;

import dev.jagt.orchestrator.job.conflict.FakeConflictWatch;
import dev.jagt.orchestrator.job.session.AliveStamp;
import dev.jagt.orchestrator.job.session.RestartAskJob;
import dev.jagt.orchestrator.job.verdict.MasterReviewJob;
import dev.jagt.orchestrator.job.verdict.MasterRuling;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.service.turn.StepDoors;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.testing.FakeAgentPresence;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.nio.file.Path;

final class FakeJobWiring {

  private final FakeJobStage stage;
  private final FakeJobFakes fakes;
  private final ReviewSweepService sweeps;
  private final MasterRuling ruling;
  private final CommandService commands;

  FakeJobWiring(
      FakeJobStage stage,
      FakeJobFakes fakes,
      ReviewSweepService sweeps,
      MasterRuling ruling,
      CommandService commands) {
    this.stage = stage;
    this.fakes = fakes;
    this.sweeps = sweeps;
    this.ruling = ruling;
    this.commands = commands;
  }

  FakeJobJobs rebuilt(StateService state) {
    Path root = stage.root();
    FakeClock clock = fakes.getClock();
    FakeJobConfig base = FakeJobConfig.of(stage, clock);
    FakeJobGit git = FakeJobGit.of(stage, base);
    FakeJobSessions sessions = FakeJobSessions.of(state, fakes, base, git);
    MasterReviewJob master =
        FakeJobMaster.of(state, base, git, FakeJobCharges.of(state, base, git, fakes), ruling);
    StepRelay relay =
        stepRelay().withRoot(root).build(state, sessions.relay(), sessions.typing(), clock);
    Notifications notifications = FakeJobNotifications.of(base, git, fakes, state).notifications();
    AliveStamp alive = new AliveStamp(base.paths().markerPaths(), clock);
    return new FakeJobJobs(
        autoReviewScheduler()
            .withRoot(root)
            .build(state, base.config(), sweeps, Runnable::run, clock, new FakeJobFaults()),
        yourMoveJob().build(state, notifications, git.changes(), base.config(), clock),
        pointWatch().withRoot(root).build(state, notifications),
        new RestartAskJob(
            sessions.activity(), new FakeAgentPresence(), relay, alive, new FakeJobFaults()),
        alive,
        master,
        new FakeConflictWatch(
            state,
            base.config(),
            clock,
            new StepDoors(relay, stepRelay().withRoot(root).standing(state, clock)),
            sessions.sessions(),
            commands,
            taskStops().withRoot(root).build(state, clock)),
        state);
  }
}
