package dev.jagt.orchestrator.notify.channel;

import static dev.jagt.orchestrator.notify.TestChannelDefBuilder.channelDef;
import static dev.jagt.orchestrator.notify.TestChannelsFileBuilder.acceptanceRouteFile;
import static dev.jagt.orchestrator.notify.TestChannelsFileBuilder.acceptanceRouteFileOfDisabledRole;
import static dev.jagt.orchestrator.notify.TestChannelsFileBuilder.channelsFile;
import static dev.jagt.orchestrator.notify.TestPlaceholdersBuilder.placeholders;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.role.RoleDefinition;
import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.flow.role.Points;
import dev.jagt.orchestrator.notify.template.RouteProblems;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.log.BoardUrl;
import dev.jagt.orchestrator.service.role.InstalledRoles;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.StandardEnvironment;

class ChannelsCheckAnswersTest {

  private final ConfigService config = mock(ConfigService.class);
  private final InstalledRoles roles = mock(InstalledRoles.class);
  private final ChannelDriver desktop = mock(ChannelDriver.class);
  private final ChannelDriver teams = mock(ChannelDriver.class);

  private ChannelsCheck check;

  @BeforeEach
  void checkOverTwoDrivers() {
    when(desktop.kind()).thenReturn("desktop");
    when(teams.kind()).thenReturn("teams");
    when(roles.points()).thenReturn(Points.builtIn());
    when(config.fileExists()).thenReturn(true);
    check =
        new ChannelsCheck(
            config,
            new RouteProblems(
                roles, placeholders().build(new BoardUrl("8290", ""), mock(NextMove.class))),
            List.of(desktop, teams),
            new DroppedChannels(new StandardEnvironment()));
  }

  @Test
  void asksAboutJagtsOwnFilesAndNotTheMachine() {
    assertThat(check.machine()).isFalse();
  }

  @Test
  @Tag("scenario:notification-routing/one-point-two-channels")
  void namesTheKindsJagtCanTellThroughWhereTheChannelKindIsNoneOfThem() {
    when(config.load())
        .thenReturn(
            channelsFile()
                .withChannels(Map.of("chat", channelDef().withKind("pager").build()))
                .build());

    assertThat(check.problems())
        .extracting(Problem::text)
        .singleElement()
        .asString()
        .contains("desktop")
        .contains("teams");
  }

  @Nested
  class AcceptanceRoleRoutes {

    @BeforeEach
    void acceptanceRoleWithItsPoint() {
      RoleDefinition acceptance = mock(RoleDefinition.class);
      when(acceptance.id()).thenReturn("acceptance");
      when(roles.definitions()).thenReturn(List.of(acceptance));
      List<Point> all = new ArrayList<>(Points.builtIn());
      all.add(new Point("acceptance-passed", "the role passed", false));
      when(roles.points()).thenReturn(all);
    }

    @Test
    @Tag("scenario:notification-routing/a-role-is-disabled")
    void notesNothingForTheRouteToThePointOfTheEnabledRole() {
      when(config.load()).thenReturn(acceptanceRouteFile().build());

      assertThat(check.notes()).isEmpty();
    }

    @Test
    @Tag("scenario:notification-routing/a-role-is-disabled")
    void warnsOnceForRouteNamingPointOfDisabledRole() {
      when(config.load()).thenReturn(acceptanceRouteFileOfDisabledRole().build());

      assertThat(check.problems()).isEmpty();
      assertThat(check.notes())
          .extracting(Problem::text)
          .singleElement()
          .asString()
          .contains("acceptance")
          .contains("disabled");
    }
  }
}
