package dev.jagt.orchestrator.notify;

import static dev.jagt.orchestrator.notify.TestChannelsFileBuilder.acceptanceRouteFile;
import static dev.jagt.orchestrator.notify.TestChannelsFileBuilder.channelsFile;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.role.RoleDefinition;
import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.flow.role.Points;
import dev.jagt.orchestrator.notify.template.RouteProblems;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.ChannelDef;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.role.InstalledRoles;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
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
            new RouteProblems(roles),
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
                .withChannels(Map.of("chat", new ChannelDef("pager", null, null)))
                .build());

    assertThat(check.problems())
        .extracting(Problem::text)
        .singleElement()
        .asString()
        .contains("desktop")
        .contains("teams");
  }

  @Test
  @Tag("scenario:notification-routing/a-role-is-disabled")
  void notesNothingForTheRouteToThePointOfTheEnabledRole() {
    RoleDefinition acceptance = mock(RoleDefinition.class);
    when(acceptance.id()).thenReturn("acceptance");
    when(roles.definitions()).thenReturn(List.of(acceptance));
    List<Point> all = new ArrayList<>(Points.builtIn());
    all.add(new Point("acceptance-passed", "the role passed", false));
    when(roles.points()).thenReturn(all);
    when(config.load()).thenReturn(acceptanceRouteFile().build());

    assertThat(check.notes()).isEmpty();
  }
}
