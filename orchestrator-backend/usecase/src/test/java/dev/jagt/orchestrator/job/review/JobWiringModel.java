package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.job.review.TestAutoReviewSchedulerBuilder.autoReviewScheduler;
import static dev.jagt.orchestrator.job.review.TestYourMoveJobBuilder.yourMoveJob;
import static dev.jagt.orchestrator.notify.TestPointWatchBuilder.pointWatch;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.job.conflict.ConflictWatchModel;
import dev.jagt.orchestrator.job.session.AliveFile;
import dev.jagt.orchestrator.job.session.AliveStamp;
import dev.jagt.orchestrator.job.session.RestartAskJob;
import dev.jagt.orchestrator.job.verdict.MasterReviewJob;
import dev.jagt.orchestrator.job.verdict.MasterRuling;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.service.turn.StepDoors;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.testing.FakeAgentPresence;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.nio.file.Path;

final class JobWiringModel {

  private final JobStageModel stage;
  private final JobFakesModel fakes;
  private final ReviewSweepService sweeps;
  private final MasterRuling ruling;
  private final CommandService commands;

  JobWiringModel(
      JobStageModel stage,
      JobFakesModel fakes,
      ReviewSweepService sweeps,
      MasterRuling ruling,
      CommandService commands) {
    this.stage = stage;
    this.fakes = fakes;
    this.sweeps = sweeps;
    this.ruling = ruling;
    this.commands = commands;
  }

  JobJobsModel rebuilt(StateService state) {
    Path root = stage.root();
    FakeClock clock = fakes.getClock();
    JobConfigModel base = JobConfigModel.of(stage, clock);
    JobGitModel git = JobGitModel.of(stage, base);
    JobSessionsModel sessions = JobSessionsModel.of(state, fakes, base, git);
    MasterReviewJob master =
        JobMasterModel.of(state, base, git, JobChargesModel.of(state, base, git, fakes), ruling);
    StepRelay relay =
        stepRelay().withRoot(root).build(state, sessions.relay(), sessions.typing(), clock);
    Notifications notifications = JobNotificationsModel.of(base, git, fakes, state).notifications();
    AliveStamp alive = new AliveStamp(new AliveFile(base.paths().markerPaths()), clock);
    return new JobJobsModel(
        autoReviewScheduler()
            .withRoot(root)
            .build(state, base.config(), sweeps, Runnable::run, clock, new FakeJobFaults()),
        yourMoveJob().build(state, notifications, git.changes(), base.config(), clock),
        pointWatch()
            .withRoot(root)
            .withClock(clock)
            .build(
                state, fakes.getDriver(), base.config(), fakes.getRetries(), mock(NextMove.class)),
        new RestartAskJob(sessions.activity(), new FakeAgentPresence(), relay, alive),
        alive,
        master,
        new ConflictWatchModel(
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
