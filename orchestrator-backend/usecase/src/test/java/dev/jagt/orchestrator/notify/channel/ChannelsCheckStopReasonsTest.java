package dev.jagt.orchestrator.notify.channel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.role.Points;
import dev.jagt.orchestrator.notify.template.Placeholders;
import dev.jagt.orchestrator.notify.template.RouteProblems;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.StopDef;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.log.BoardUrl;
import dev.jagt.orchestrator.service.role.InstalledRoles;
import dev.jagt.orchestrator.testing.FakeCodeHost;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.StandardEnvironment;

class ChannelsCheckStopReasonsTest {

  private final ConfigService config = mock(ConfigService.class);
  private final InstalledRoles roles = mock(InstalledRoles.class);

  private ChannelsCheck check;

  @BeforeEach
  void checkOverRoutesOfBuiltInPoints() {
    ChannelDriver desktop = mock(ChannelDriver.class);
    when(desktop.kind()).thenReturn("desktop");
    when(roles.points()).thenReturn(Points.builtIn());
    when(config.fileExists()).thenReturn(true);
    check =
        new ChannelsCheck(
            config,
            new RouteProblems(
                roles,
                new Placeholders(
                    new BoardUrl("8290", ""), mock(NextMove.class), config, new FakeCodeHost())),
            List.of(desktop),
            new DroppedChannels(new StandardEnvironment()));
  }

  @Test
  @Tag("scenario:notification-routing/an-unknown-reason")
  void refusesStopKeyNamingNoReasonAndNamesTheReasons() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withNotifications(
                    new NotificationsConfig(null, null, Map.of("cost", new StopDef("owner")))));

    assertThat(check.problems())
        .extracting(Problem::key, Problem::text)
        .containsExactly(
            tuple(
                "orchestrator.notifications.stops.cost",
                "orchestrator.notifications.stops.cost names no stop reason; the reasons are"
                    + " [not-reproducible, budget, protected-path, loop, infra, unowned]"));
  }

  @Test
  void acceptsStopKeyNamingReason() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withNotifications(
                    new NotificationsConfig(
                        null, null, Map.of("not-reproducible", new StopDef("tester")))));

    assertThat(check.problems()).isEmpty();
  }
}
