package dev.jagt.orchestrator.notify;

import static dev.jagt.orchestrator.notify.TestChannelsFileBuilder.acceptanceRouteFileOfDisabledRole;
import static dev.jagt.orchestrator.notify.TestChannelsFileBuilder.channelsFile;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.role.RoleDefinition;
import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.flow.role.Points;
import dev.jagt.orchestrator.notify.template.RouteProblems;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.ChannelDef;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.RouteDef;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.role.InstalledRoles;
import java.util.ArrayList;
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
            new RouteProblems(roles),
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
                          .withChannels(Map.of("desktop", new ChannelDef("desktop", null, null)))
                          .withPoints(
                              Map.of("deployd", List.of(new RouteDef("desktop", "t", "x"))))));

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
                              Map.of("deployed", List.of(new RouteDef("team", "t", "x"))))));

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
                          .withChannels(Map.of("desktop", new ChannelDef("desktop", null, null)))
                          .withPoints(
                              Map.of("deployed", List.of(new RouteDef("desktop", "t", " "))))));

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
                          .withChannels(Map.of("desktop", new ChannelDef("desktop", null, null)))
                          .withPoints(
                              Map.of(
                                  "deployed", List.of(new RouteDef("desktop", "t", "{shaa}"))))));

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
                          .withChannels(Map.of("desktop", new ChannelDef("desktop", null, null)))
                          .withPoints(
                              Map.of(
                                  "usage",
                                  List.of(new RouteDef("desktop", "t", "{task} {body}"))))));
      when(roles.points()).thenReturn(List.of(Point.USAGE));

      assertThat(check.problems())
          .extracting(Problem::text)
          .singleElement()
          .asString()
          .contains("{task}")
          .contains("usage");
    }

    @Test
    void warnsOnceForRouteNamingPointOfDisabledRole() {
      RoleDefinition acceptance = mock(RoleDefinition.class);
      when(acceptance.id()).thenReturn("acceptance");
      List<Point> all = new ArrayList<>(Points.builtIn());
      all.add(new Point("acceptance-passed", "the role passed", false));
      when(roles.points()).thenReturn(all);
      when(roles.definitions()).thenReturn(List.of(acceptance));
      when(config.load()).thenReturn(acceptanceRouteFileOfDisabledRole().build());
      when(desktop.kind()).thenReturn("desktop");
      ChannelsCheck check =
          new ChannelsCheck(
              config, new RouteProblems(roles), List.of(desktop), new DroppedChannels(environment));

      assertThat(check.problems()).isEmpty();
      assertThat(check.notes())
          .extracting(Problem::text)
          .singleElement()
          .asString()
          .contains("acceptance")
          .contains("disabled");
    }
  }

  @Nested
  class ChannelDeclaration {
    @Test
    void refusesChannelOfKindNoDriverTells() {
      when(config.load())
          .thenReturn(
              channelsFile()
                  .withChannels(Map.of("chat", new ChannelDef("pager", null, null)))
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
                  .withChannels(Map.of("chat", new ChannelDef("pager", null, null)))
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
                              Map.of("chat", new ChannelDef("teams", "ABC_HOOK", null)))));

      assertThat(check.problems()).isEmpty();
    }

    @Test
    void refusesTeamsChannelNamingNoWebhookEnv() {
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withNotifications(
                      NotificationsConfig.defaults()
                          .withChannels(Map.of("chat", new ChannelDef("teams", null, null)))));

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
                              Map.of("ops", new ChannelDef("command", null, List.of())))));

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
                          .withChannels(Map.of("desk", new ChannelDef("desktop", null, null)))));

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
                                  "ops", new ChannelDef("command", "ABC_HOOK", List.of("cat"))))));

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
                          .withChannels(Map.of("team", new ChannelDef("teams", "ABC_HOOK", null)))
                          .withPoints(
                              Map.of("deployed", List.of(new RouteDef("team", "t", "x"))))));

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
                                  "team", new ChannelDef("teams", "ABC_HOOK", null),
                                  "ops", new ChannelDef("teams", "OPS_HOOK", null)))
                          .withPoints(
                              Map.of(
                                  "deployed", List.of(new RouteDef("team", "t", "x")),
                                  "merged", List.of(new RouteDef("ops", "t", "x"))))));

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
                              Map.of("team", new ChannelDef("teams", "ABC_HOOK", null)))));

      assertThat(check.marks())
          .extracting(ReachLost::host, ReachLost::said)
          .containsExactly(
              tuple("team", "team tells nothing: the environment variable ABC_HOOK is not set"));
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
                                  "team", new ChannelDef("teams", "ABC_HOOK", null),
                                  "desktop", new ChannelDef("desktop", null, null)))
                          .withPoints(
                              Map.of(
                                  "deployed",
                                  List.of(
                                      new RouteDef("team", "t", "x"),
                                      new RouteDef("desktop", "t", "x"))))));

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
                          .withChannels(Map.of("desktop", new ChannelDef("desktop", null, null)))
                          .withPoints(
                              Map.of(
                                  "deployed",
                                  List.of(
                                      new RouteDef(
                                          "desktop",
                                          "jagt · {alias}",
                                          "{sha} {pipeline} {board}"))))));

      assertThat(check.problems()).isEmpty();
    }

    @Test
    void reportsEveryProblemAtOnce() {
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withNotifications(
                      NotificationsConfig.defaults()
                          .withChannels(Map.of("chat", new ChannelDef("pager", null, null)))
                          .withPoints(
                              Map.of(
                                  "deployd", List.of(new RouteDef("ghost", "t", "{nope}")),
                                  "deployed", List.of(new RouteDef("chat", "t", ""))))));

      assertThat(check.problems()).hasSizeGreaterThanOrEqualTo(5);
    }

    @Test
    void notesOnceThatNothingWillBeToldWhereNoNotificationsBlockIsWritten() {
      when(roles.points()).thenReturn(Points.builtIn());
      when(config.load()).thenReturn(ConfigFile.defaults());
      ChannelsCheck check =
          new ChannelsCheck(
              config, new RouteProblems(roles), List.of(desktop), new DroppedChannels(environment));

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
                          .withChannels(Map.of("desktop", new ChannelDef("desktop", null, null)))
                          .withPoints(
                              Map.of("deployed", List.of(new RouteDef("desktop", "t", "x"))))));

      assertThat(check.notes()).isEmpty();
    }
  }
}
