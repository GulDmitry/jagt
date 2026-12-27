package dev.jagt.orchestrator.notify.route;

import static dev.jagt.orchestrator.notify.TestChannelDefBuilder.channelDef;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.notify.channel.DroppedChannels;
import dev.jagt.orchestrator.notify.route.Routes.Routed;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.RouteDef;
import dev.jagt.orchestrator.service.ConfigService;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

class RoutesTest {

  private final ConfigService config = mock(ConfigService.class);
  private final StandardEnvironment environment = new StandardEnvironment();
  private final Routes routes = new Routes(config, new DroppedChannels(environment));

  @Test
  void routesOnePointToTwoChannelsEachWithItsOwnText() {
    environment
        .getPropertySources()
        .addFirst(new MapPropertySource("test", Map.of("TEAMS_HOOK", "https://example.invalid")));
    NotificationsConfig notifications =
        NotificationsConfig.defaults()
            .withChannels(
                Map.of(
                    "desktop", channelDef().withKind("desktop").build(),
                    "team", channelDef().withKind("teams").withWebhookEnv("TEAMS_HOOK").build()))
            .withPoints(
                Map.of(
                    "deployed",
                    List.of(
                        new RouteDef("desktop", "jagt · {task}", "{sha}", null, null),
                        new RouteDef("team", null, "{alias} is live", null, null))));

    when(config.load()).thenReturn(ConfigFile.defaults().withNotifications(notifications));

    List<Routed> routed = routes.of("deployed");

    assertThat(routed)
        .containsExactly(
            new Routed(
                new ChannelAddress("desktop", "desktop", "", List.of()),
                "jagt · {task}",
                "{sha}",
                Map.of(),
                Optional.empty()),
            new Routed(
                new ChannelAddress("team", "teams", "TEAMS_HOOK", List.of()),
                "",
                "{alias} is live",
                Map.of(),
                Optional.empty()));
  }

  @Test
  void carriesRoutesWhenEntriesAndItsExpiresWindow() {
    NotificationsConfig notifications =
        NotificationsConfig.defaults()
            .withChannels(Map.of("desktop", channelDef().withKind("desktop").build()))
            .withPoints(
                Map.of(
                    "deployed",
                    List.of(
                        new RouteDef("desktop", "t", "x", Map.of("request", "present"), "20m"))));
    when(config.load()).thenReturn(ConfigFile.defaults().withNotifications(notifications));

    assertThat(routes.of("deployed"))
        .singleElement()
        .satisfies(routed -> {
          assertThat(routed.when()).containsExactly(Map.entry("request", "present"));
          assertThat(routed.expires()).contains(Duration.ofMinutes(20));
        });
  }

  @Test
  void routesPointToNobodyWhenNoRouteNamesIt() {
    NotificationsConfig notifications =
        NotificationsConfig.defaults()
            .withChannels(Map.of("desktop", channelDef().withKind("desktop").build()))
            .withPoints(Map.of("deployed", List.of(new RouteDef("desktop", "t", "x", null, null))));

    when(config.load()).thenReturn(ConfigFile.defaults().withNotifications(notifications));

    assertThat(routes.of("merged")).isEmpty();
  }

  @Test
  void skipsRouteNamingChannelThatIsNotDeclared() {
    NotificationsConfig notifications =
        NotificationsConfig.defaults()
            .withPoints(Map.of("deployed", List.of(new RouteDef("ghost", "t", "x", null, null))));

    when(config.load()).thenReturn(ConfigFile.defaults().withNotifications(notifications));

    assertThat(routes.of("deployed")).isEmpty();
  }

  @Test
  void skipsRouteToChannelWhoseWebhookEnvIsNotSet() {
    NotificationsConfig notifications =
        NotificationsConfig.defaults()
            .withChannels(
                Map.of(
                    "desktop", channelDef().withKind("desktop").build(),
                    "team", channelDef().withKind("teams").withWebhookEnv("TEAMS_HOOK").build()))
            .withPoints(
                Map.of(
                    "deployed",
                    List.of(
                        new RouteDef("desktop", "t", "x", null, null),
                        new RouteDef("team", "t", "x", null, null))));

    when(config.load()).thenReturn(ConfigFile.defaults().withNotifications(notifications));

    assertThat(routes.of("deployed"))
        .extracting(routed -> routed.channel().name())
        .containsExactly("desktop");
  }

  @Test
  void namesEveryDeclaredChannelSortedByNameWhetherRoutedOrNot() {
    NotificationsConfig notifications =
        NotificationsConfig.defaults()
            .withChannels(
                Map.of(
                    "team", channelDef().withKind("teams").build(),
                    "chat", channelDef().withKind("model").build()));

    when(config.load()).thenReturn(ConfigFile.defaults().withNotifications(notifications));

    assertThat(routes.channelNames()).containsExactly("chat", "team");
  }
}
