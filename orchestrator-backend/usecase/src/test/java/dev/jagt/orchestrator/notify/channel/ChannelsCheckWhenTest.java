package dev.jagt.orchestrator.notify.channel;

import static dev.jagt.orchestrator.notify.TestModelRoutesBuilder.modelRoutes;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.role.Points;
import dev.jagt.orchestrator.notify.template.Placeholders;
import dev.jagt.orchestrator.notify.template.RouteProblems;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.RouteDef;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.log.BoardUrl;
import dev.jagt.orchestrator.service.role.InstalledRoles;
import dev.jagt.orchestrator.testing.FakeCodeHost;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.StandardEnvironment;

class ChannelsCheckWhenTest {

  private final ConfigService config = mock(ConfigService.class);
  private final InstalledRoles roles = mock(InstalledRoles.class);
  private final ChannelDriver model = mock(ChannelDriver.class);
  private ChannelsCheck check;

  @BeforeEach
  void checkOverModelDriver() {
    when(model.kind()).thenReturn("model");
    when(roles.points()).thenReturn(Points.builtIn());
    when(config.fileExists()).thenReturn(true);
    check =
        new ChannelsCheck(
            config,
            new RouteProblems(
                roles,
                new Placeholders(
                    new BoardUrl("8290", ""), mock(NextMove.class), config, new FakeCodeHost())),
            List.of(model),
            new DroppedChannels(new StandardEnvironment()));
  }

  @Test
  void refusesWhenEntryNamingUnknownPlaceholder() {
    when(config.load())
        .thenReturn(
            modelRoutes()
                .build(new RouteDef("chat", null, null, Map.of("requestTitel", "present"), null)));

    assertThat(check.problems())
        .extracting(Problem::text)
        .singleElement()
        .asString()
        .contains("points.deployed.when names the placeholder 'requestTitel'");
  }

  @Test
  void refusesAnExpiresThatIsNoDuration() {
    when(config.load())
        .thenReturn(modelRoutes().build(new RouteDef("chat", null, null, null, "soon")));

    assertThat(check.problems())
        .extracting(Problem::text)
        .singleElement()
        .asString()
        .contains(".expires is 'soon'");
  }

  @Test
  void asksNoTitleOrTextOfRouteToModelChannel() {
    when(config.load())
        .thenReturn(
            modelRoutes()
                .build(new RouteDef("chat", null, null, Map.of("request", "present"), "20m")));

    assertThat(check.problems()).isEmpty();
  }
}
