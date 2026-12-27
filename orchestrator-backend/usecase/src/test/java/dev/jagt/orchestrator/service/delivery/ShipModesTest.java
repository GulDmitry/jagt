package dev.jagt.orchestrator.service.delivery;

import static dev.jagt.orchestrator.service.TestProjectConfigBuilder.projectConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.deploy.ShipConfig;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ShipModesTest {

  private final ConfigService configService = mock(ConfigService.class);

  @Test
  void jagtShipsWhereTheProjectShipsByJagtAndNamesOneCodeHost() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "proj",
                        projectConfig()
                            .withCodeHost("github")
                            .withShip(new ShipConfig("jagt", null))
                            .build())));

    assertThat(new ShipModes(configService).jagtShips("proj")).isTrue();
  }

  @Test
  void sessionShipsWhereTheProjectShipsBySession() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(Map.of("proj", projectConfig().withCodeHost("github").build())));

    assertThat(new ShipModes(configService).jagtShips("proj")).isFalse();
  }
}
