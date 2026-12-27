package dev.jagt.orchestrator.notify;

import static dev.jagt.orchestrator.notify.TestPlaceholdersBuilder.placeholders;
import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;

import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.notify.channel.DroppedChannels;
import dev.jagt.orchestrator.notify.delivery.ChannelLanes;
import dev.jagt.orchestrator.notify.delivery.DeliveryLedger;
import dev.jagt.orchestrator.notify.delivery.DeliveryReports;
import dev.jagt.orchestrator.notify.delivery.Outbox;
import dev.jagt.orchestrator.notify.delivery.PointAdmission;
import dev.jagt.orchestrator.notify.delivery.RetryWindow;
import dev.jagt.orchestrator.notify.delivery.SendGate;
import dev.jagt.orchestrator.notify.point.PointStands;
import dev.jagt.orchestrator.notify.route.Messages;
import dev.jagt.orchestrator.notify.route.Routes;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.log.BoardUrl;
import dev.jagt.orchestrator.service.role.InstalledRoles;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeReach;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import lombok.With;
import org.springframework.core.env.StandardEnvironment;

@With
public record TestPointWatchBuilder(Path root, Arbiter.Profile profile, Clock clock, Reach reach) {

  public static TestPointWatchBuilder pointWatch() {
    return new TestPointWatchBuilder(
        Path.of("/state"), Arbiter.Profile.OFF, new FakeClock(), new FakeReach());
  }

  public PointWatch build(
      StateService state,
      ChannelDriver driver,
      ConfigService config,
      ScheduledExecutorService timer,
      NextMove next) {
    PointStands stands =
        new PointStands(
            new InstalledRoles(orchestratorPaths().withRoot(root).build()), _ -> profile, config);
    Routes routes = new Routes(config, new DroppedChannels(new StandardEnvironment()));
    Messages messages = new Messages(placeholders().build(new BoardUrl("8290", ""), next));
    DeliveryLedger ledger = new DeliveryLedger(state, clock);
    Outbox outbox =
        new Outbox(
            new ChannelLanes(Runnable::run, Runnable::run, timer),
            new SendGate(state, stands, routes, messages, List.of(driver)),
            ledger,
            new DeliveryReports(reach),
            new RetryWindow(clock));
    return new PointWatch(
        state, stands, new PointAdmission(routes, messages, ledger), ledger, outbox);
  }
}
