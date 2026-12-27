package dev.jagt.orchestrator.notify.channel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.source.ConfigSource;
import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.role.Points;
import dev.jagt.orchestrator.notify.template.Placeholders;
import dev.jagt.orchestrator.notify.template.RouteProblems;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.KeptNumbers;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.log.BoardUrl;
import dev.jagt.orchestrator.service.master.ActStops;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.role.InstalledRoles;
import dev.jagt.orchestrator.testing.FakeCodeHost;
import dev.jagt.orchestrator.testing.FakeConfigInputs;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.StandardEnvironment;

class ChannelsCheckDistRoutesTest {

  @Test
  void shippedExampleRoutesTodaysBannersAndPassesTheStartCheck() {
    Path dist = Path.of("../../jagt.desktop.yml.dist").toAbsolutePath().normalize();
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults().withConfigFile(dist.toString()), FakeHost.machine());
    ConfigService config =
        new ConfigService(
            new ConfigSource(paths, new FakeConfigInputs()),
            mock(AgentTranscript.class),
            mock(ActStops.class),
            new Checkers(new TaskChart(Composition.builtIn())),
            new KeptNumbers(new ReachLedger()));
    InstalledRoles roles = mock(InstalledRoles.class);
    when(roles.points()).thenReturn(Points.builtIn());
    ChannelDriver desktop = mock(ChannelDriver.class);
    when(desktop.kind()).thenReturn("desktop");
    ChannelsCheck check =
        new ChannelsCheck(
            config,
            new RouteProblems(
                roles,
                new Placeholders(
                    new BoardUrl("8290", ""), mock(NextMove.class), config, new FakeCodeHost())),
            List.of(desktop),
            new DroppedChannels(new StandardEnvironment()));

    assertThat(check.problems()).isEmpty();
    assertThat(check.notes()).isEmpty();
    assertThat(config.load().notifications().routeDefs().keySet())
        .containsExactlyInAnyOrder(
            "your-move",
            "stopped",
            "auto-review",
            "conflict-stalled",
            "request-opened",
            "housekeeping",
            "install",
            "usage",
            "custom-job");
  }

  @Test
  void configurationPageShowsCommentedTeamsChannel() throws Exception {
    Path page =
        Path.of("../../docs/configuration/reviews-notifications-board.md")
            .toAbsolutePath()
            .normalize();

    assertThat(Files.readAllLines(page))
        .anyMatch(line -> line.matches("\\s*# chat: \\{ kind: teams, webhookEnv: \\w+ \\}.*"));
  }
}
