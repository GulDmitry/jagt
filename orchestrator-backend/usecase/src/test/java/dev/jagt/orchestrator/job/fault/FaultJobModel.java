package dev.jagt.orchestrator.job.fault;

import static dev.jagt.orchestrator.job.TestStuckLogBuilder.stuckLog;
import static dev.jagt.orchestrator.job.master.TestMasterDeployJobBuilder.masterDeployJob;
import static dev.jagt.orchestrator.job.reconcile.TestReconcileEffectsBuilder.reconcileEffects;
import static dev.jagt.orchestrator.job.review.TestAutoReviewSchedulerBuilder.autoReviewScheduler;
import static dev.jagt.orchestrator.job.review.TestYourMoveJobBuilder.yourMoveJob;
import static dev.jagt.orchestrator.job.session.TestWatchdogServiceBuilder.watchdogService;
import static dev.jagt.orchestrator.job.usage.TestRateLimitEndingBuilder.rateLimitEnding;
import static dev.jagt.orchestrator.notify.TestPointWatchBuilder.pointWatch;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.Reconciliations;
import dev.jagt.orchestrator.job.PointSweep;
import dev.jagt.orchestrator.job.StepClocks;
import dev.jagt.orchestrator.job.deploy.DeployPress;
import dev.jagt.orchestrator.job.idlesession.SessionEndings;
import dev.jagt.orchestrator.job.reconcile.DeployEffect;
import dev.jagt.orchestrator.job.reconcile.ReconcileJob;
import dev.jagt.orchestrator.job.tracker.TicketCloseJob;
import dev.jagt.orchestrator.job.tracker.TrackerClose;
import dev.jagt.orchestrator.notify.ChannelPosts;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.port.channel.NotificationSink;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TestFixedConfigServiceBuilder;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.nio.file.Path;
import java.util.List;

final class FaultJobModel {

  private static final ChannelAddress CHANNEL = new ChannelAddress("team", "fake", "", List.of());

  private final Path root;
  private final FaultSceneModel scene;
  private final FaultPortsModel ports;

  FaultJobModel(Path root, FaultSceneModel scene, FaultPortsModel ports) {
    this.root = root;
    this.scene = scene;
    this.ports = ports;
  }

  FaultStackModel.Jobs build(
      StateService state, ConfigService config, TaskStops stops, Reconciliations reconciliations) {
    var clock = scene.clock();
    ChannelPosts posts =
        new ChannelPosts(
            List.of(ports.getChannel()), ports.getReach(), Runnable::run, ports.getLater());
    NotificationSink sink =
        sent ->
            posts.post(
                CHANNEL,
                new ChannelMessage(sent.point(), sent.taskId(), null, sent.title(), sent.body()));
    return new FaultStackModel.Jobs(
        watchdogService()
            .withRoot(root)
            .build(state, ports.getProbe(), clock, mock(SessionEndings.class)),
        new ReconcileJob(
            reconciliations,
            new StepClocks(OrchestratorProperties.defaults(), config, ports.getReach()),
            config,
            ports.getWorktrees(),
            reconcileEffects(state)
                .build(
                    List.of(
                        new DeployEffect(
                            ports.getCodeHost(),
                            state,
                            clock,
                            new DeployPress(config, ports.getCommands(), state))),
                    stops,
                    rateLimitEnding(state).build(),
                    stuckLog(root).build())),
        masterDeployJob().build(config, ports.getCommands(), ports.getDiffs(), stops, state, clock),
        new TicketCloseJob(
            config,
            state,
            new TrackerClose(ports.getTickets(), ports.getWorkflow(), ports.getWorktrees()),
            ports.getCommands(),
            clock),
        new PointSweep(pointWatch().withRoot(root).build(state, sink)),
        autoReviewScheduler()
            .build(
                state,
                new TestFixedConfigServiceBuilder(autoReviewScheduler().enabledConfig()).build(),
                ports.getSweep(),
                Runnable::run,
                clock,
                new FakeJobFaults()),
        yourMoveJob().build(state, ports.getNotifications(), ports.getWorktrees(), config, clock));
  }
}
