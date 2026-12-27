package dev.jagt.orchestrator.notify.channel;

import static dev.jagt.orchestrator.notify.TestChannelDefBuilder.channelDef;
import static dev.jagt.orchestrator.notify.TestChannelsFileBuilder.channelsFile;
import static dev.jagt.orchestrator.notify.TestPlaceholdersBuilder.placeholders;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.flow.role.Points;
import dev.jagt.orchestrator.notify.template.RouteProblems;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.RouteDef;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.log.BoardUrl;
import dev.jagt.orchestrator.service.role.InstalledRoles;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

class ChannelsCheckTest {

  private final ConfigService config = mock(ConfigService.class);
  private final InstalledRoles roles = mock(InstalledRoles.class);
  private final ChannelDriver desktop = mock(ChannelDriver.class);
  private final ChannelDriver command = mock(ChannelDriver.class);
  private final ChannelDriver teams = mock(ChannelDriver.class);
  private final StandardEnvironment environment = new StandardEnvironment();
  private final RouteProblems routeProblems =
      new RouteProblems(
          roles, placeholders().build(new BoardUrl("8290", ""), mock(NextMove.class)));

  private ChannelsCheck check;

  @BeforeEach
  void checkOverTheThreeDrivers() {
    when(desktop.kind()).thenReturn("desktop");
    when(command.kind()).thenReturn("command");
    when(teams.kind()).thenReturn("teams");
    when(teams.needsSecret()).thenReturn(true);
    when(roles.points()).thenReturn(Points.builtIn());
    when(config.fileExists()).thenReturn(true);
    check =
        new ChannelsCheck(
            config,
            routeProblems,
            List.of(desktop, command, teams),
            new DroppedChannels(environment));
  }

  @Nested
  class RouteRefusals {
    @Test
    void refusesRouteNamingPointNoCatalogueHas() {
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withNotifications(
                      NotificationsConfig.defaults()
                          .withChannels(Map.of("desktop", channelDef().withKind("desktop").build()))
                          .withPoints(
                              Map.of(
                                  "deployd",
                                  List.of(new RouteDef("desktop", "t", "x", null, null))))));

      assertThat(check.problems())
          .extracting(Problem::key)
          .containsExactly("orchestrator.notifications.points.deployd");
    }

    @Test
    void refusesRouteNamingChannelNotDeclared() {
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withNotifications(
                      NotificationsConfig.defaults()
                          .withPoints(
                              Map.of(
                                  "deployed",
                                  List.of(new RouteDef("team", "t", "x", null, null))))));

      assertThat(check.problems())
          .extracting(Problem::text)
          .singleElement()
          .asString()
          .contains("orchestrator.notifications.points.deployed")
          .contains("'team'");
    }

    @Test
    void refusesRouteWithNoText() {
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withNotifications(
                      NotificationsConfig.defaults()
                          .withChannels(Map.of("desktop", channelDef().withKind("desktop").build()))
                          .withPoints(
                              Map.of(
                                  "deployed",
                                  List.of(new RouteDef("desktop", "t", " ", null, null))))));

      assertThat(check.problems())
          .extracting(Problem::text)
          .singleElement()
          .asString()
          .contains("no text");
    }

    @Test
    void refusesUnknownPlaceholderNamingIt() {
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withNotifications(
                      NotificationsConfig.defaults()
                          .withChannels(Map.of("desktop", channelDef().withKind("desktop").build()))
                          .withPoints(
                              Map.of(
                                  "deployed",
                                  List.of(new RouteDef("desktop", "t", "{shaa}", null, null))))));

      assertThat(check.problems())
          .extracting(Problem::text)
          .singleElement()
          .asString()
          .contains("{shaa}");
    }

    @Test
    void refusesTaskPlaceholderOnPointStandingFromNoTask() {
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withNotifications(
                      NotificationsConfig.defaults()
                          .withChannels(Map.of("desktop", channelDef().withKind("desktop").build()))
                          .withPoints(
                              Map.of(
                                  "usage",
                                  List.of(
                                      new RouteDef(
                                          "desktop", "t", "{task} {body}", null, null))))));
      when(roles.points()).thenReturn(List.of(Point.USAGE));

      assertThat(check.problems())
          .extracting(Problem::text)
          .singleElement()
          .asString()
          .contains("{task}")
          .contains("usage");
    }
  }

  @Nested
  class ChannelDeclaration {
    @Test
    void refusesChannelOfKindNoDriverTells() {
      when(config.load())
          .thenReturn(
              channelsFile()
                  .withChannels(Map.of("chat", channelDef().withKind("pager").build()))
                  .build());

      assertThat(check.problems())
          .extracting(Problem::key)
          .containsExactly("orchestrator.notifications.channels.chat.kind");
    }

    @Test
    void namesTheKindsTheDriversTellInTheRefusalOfUnknownKind() {
      when(config.load())
          .thenReturn(
              channelsFile()
                  .withChannels(Map.of("chat", channelDef().withKind("pager").build()))
                  .build());

      assertThat(check.problems())
          .extracting(Problem::text)
          .singleElement()
          .asString()
          .contains("the kinds jagt can tell through are [")
          .contains("desktop", "command", "teams");
    }

    @Test
    void acceptsTeamsChannelWhoseWebhookEnvIsSet() {
      environment
          .getPropertySources()
          .addFirst(new MapPropertySource("test", Map.of("ABC_HOOK", "https://example.invalid")));
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withNotifications(
                      NotificationsConfig.defaults()
                          .withChannels(
                              Map.of(
                                  "chat",
                                  channelDef()
                                      .withKind("teams")
                                      .withWebhookEnv("ABC_HOOK")
                                      .build()))));

      assertThat(check.problems()).isEmpty();
    }

    @Test
    void refusesTeamsChannelNamingNoWebhookEnv() {
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withNotifications(
                      NotificationsConfig.defaults()
                          .withChannels(Map.of("chat", channelDef().withKind("teams").build()))));

      assertThat(check.problems())
          .extracting(Problem::key)
          .containsExactly("orchestrator.notifications.channels.chat.webhookEnv");
    }

    @Test
    void refusesWhatTheDriverOfTheKindFindsWrongWithTheChannel() {
      when(command.faults(new ChannelAddress("ops", "command", "", List.of())))
          .thenReturn(List.of(new ChannelDriver.Fault("command", "is empty, so nothing is run")));
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withNotifications(
                      NotificationsConfig.defaults()
                          .withChannels(
                              Map.of(
                                  "ops",
                                  channelDef()
                                      .withKind("command")
                                      .withCommand(List.of())
                                      .build()))));

      assertThat(check.problems())
          .extracting(Problem::key)
          .containsExactly("orchestrator.notifications.channels.ops.command");
    }

    @Test
    void asksOnlyTheDriverOfTheChannelsKindForFaults() {
      when(command.faults(any()))
          .thenReturn(List.of(new ChannelDriver.Fault("command", "is empty, so nothing is run")));
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withNotifications(
                      NotificationsConfig.defaults()
                          .withChannels(Map.of("desk", channelDef().withKind("desktop").build()))));

      assertThat(check.problems()).isEmpty();
    }

    @Test
    void acceptsChannelWhoseWebhookEnvIsSet() {
      environment
          .getPropertySources()
          .addFirst(new MapPropertySource("test", Map.of("ABC_HOOK", "https://example.invalid")));
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withNotifications(
                      NotificationsConfig.defaults()
                          .withChannels(
                              Map.of(
                                  "ops",
                                  channelDef()
                                      .withKind("command")
                                      .withWebhookEnv("ABC_HOOK")
                                      .withCommand(List.of("cat"))
                                      .build()))));

      assertThat(check.problems()).isEmpty();
    }
  }

  @Nested
  class ChannelDrops {
    @Test
    void startsWithoutChannelWhoseWebhookEnvIsNotSet() {
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withNotifications(
                      NotificationsConfig.defaults()
                          .withChannels(
                              Map.of(
                                  "team",
                                  channelDef()
                                      .withKind("teams")
                                      .withWebhookEnv("ABC_HOOK")
                                      .build()))
                          .withPoints(
                              Map.of(
                                  "deployed",
                                  List.of(new RouteDef("team", "t", "x", null, null))))));

      assertThat(check.problems()).isEmpty();
      assertThat(check.notes())
          .extracting(Problem::text)
          .singleElement()
          .asString()
          .contains("orchestrator.notifications.channels.team.webhookEnv")
          .contains("'ABC_HOOK'")
          .contains("told nowhere: [deployed]");
    }

    @Test
    void namesForEachDroppedChannelOnlyThePointsRoutedToIt() {
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withNotifications(
                      NotificationsConfig.defaults()
                          .withChannels(
                              Map.of(
                                  "team",
                                      channelDef()
                                          .withKind("teams")
                                          .withWebhookEnv("ABC_HOOK")
                                          .build(),
                                  "ops",
                                      channelDef()
                                          .withKind("teams")
                                          .withWebhookEnv("OPS_HOOK")
                                          .build()))
                          .withPoints(
                              Map.of(
                                  "deployed", List.of(new RouteDef("team", "t", "x", null, null)),
                                  "merged", List.of(new RouteDef("ops", "t", "x", null, null))))));

      assertThat(check.notes())
          .extracting(Problem::text)
          .containsExactly(
              "orchestrator.notifications.channels.ops.webhookEnv names the environment variable"
                  + " 'OPS_HOOK', which is not set, so ops tells nothing; told nowhere: [merged]",
              "orchestrator.notifications.channels.team.webhookEnv names the environment variable"
                  + " 'ABC_HOOK', which is not set, so team tells nothing; told nowhere: [deploye"
                  + "d]");
    }

    @Test
    void marksChannelWhoseWebhookEnvIsNotSet() {
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withNotifications(
                      NotificationsConfig.defaults()
                          .withChannels(
                              Map.of(
                                  "team",
                                  channelDef()
                                      .withKind("teams")
                                      .withWebhookEnv("ABC_HOOK")
                                      .build()))));

      assertThat(check.marks()).extracting(ReachLost::host).containsExactly("team");
      assertThat(check.marks())
          .extracting(ReachLost::said)
          .containsExactly("team tells nothing: the environment variable ABC_HOOK is not set");
    }

    @Test
    void namesNoPointToldNowhereWhereAnotherChannelStillTellsIt() {
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withNotifications(
                      NotificationsConfig.defaults()
                          .withChannels(
                              Map.of(
                                  "team",
                                      channelDef()
                                          .withKind("teams")
                                          .withWebhookEnv("ABC_HOOK")
                                          .build(),
                                  "desktop", channelDef().withKind("desktop").build()))
                          .withPoints(
                              Map.of(
                                  "deployed",
                                  List.of(
                                      new RouteDef("team", "t", "x", null, null),
                                      new RouteDef("desktop", "t", "x", null, null))))));

      assertThat(check.notes())
          .extracting(Problem::text)
          .singleElement()
          .asString()
          .doesNotContain("told nowhere");
    }
  }

  @Nested
  class ProblemReporting {
    @Test
    void findsNothingWrongWithRoutesToDeclaredChannelsOfKnownPoints() {
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withNotifications(
                      NotificationsConfig.defaults()
                          .withChannels(Map.of("desktop", channelDef().withKind("desktop").build()))
                          .withPoints(
                              Map.of(
                                  "deployed",
                                  List.of(
                                      new RouteDef(
                                          "desktop",
                                          "jagt · {alias}",
                                          "{sha} {pipeline} {board}",
                                          null,
                                          null))))));

      assertThat(check.problems()).isEmpty();
    }

    @Test
    void reportsEveryProblemAtOnce() {
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withNotifications(
                      NotificationsConfig.defaults()
                          .withChannels(Map.of("chat", channelDef().withKind("pager").build()))
                          .withPoints(
                              Map.of(
                                  "deployd",
                                      List.of(new RouteDef("ghost", "t", "{nope}", null, null)),
                                  "deployed",
                                      List.of(new RouteDef("chat", "t", "", null, null))))));

      assertThat(check.problems()).hasSizeGreaterThanOrEqualTo(5);
    }

    @Test
    void notesOnceThatNothingWillBeToldWhereNoNotificationsBlockIsWritten() {
      when(roles.points()).thenReturn(Points.builtIn());
      when(config.load()).thenReturn(ConfigFile.defaults());
      ChannelsCheck check =
          new ChannelsCheck(
              config, routeProblems, List.of(desktop), new DroppedChannels(environment));

      assertThat(check.problems()).isEmpty();
      assertThat(check.notes())
          .extracting(Problem::text)
          .singleElement()
          .asString()
          .contains("nothing will be told");
    }

    @Test
    void notesNothingWhereOneRouteIsWritten() {
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withNotifications(
                      NotificationsConfig.defaults()
                          .withChannels(Map.of("desktop", channelDef().withKind("desktop").build()))
                          .withPoints(
                              Map.of(
                                  "deployed",
                                  List.of(new RouteDef("desktop", "t", "x", null, null))))));

      assertThat(check.notes()).isEmpty();
    }
  }
}
