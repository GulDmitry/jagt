package dev.jagt.orchestrator.service.delivery;

import static dev.jagt.orchestrator.service.TestProjectConfigBuilder.projectConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.ReportRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.ShipConfig;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PushClearanceTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final PushClearance clearance =
      new PushClearance(
          new ShipModes(configService),
          configService,
          new ReportRules(new TaskChart(Composition.builtIn())));

  @Test
  @Tag("scenario:git/skipping-the-hook")
  void holdsSessionPushFromWorkWhileTheProjectOwesVerificationRun() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of("proj", projectConfig().withVerifyCommand(List.of("make")).build())));

    assertThat(
            clearance.sessionHold(
                TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build()))
        .contains(PushHold.UNVERIFIED);
  }

  @Test
  void clearsSessionPushOnceTheShipFollowsPassedRun() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of("proj", projectConfig().withVerifyCommand(List.of("make")).build())));

    assertThat(
            clearance.sessionHold(TaskStateBuilder.of("proj", "/wt", TaskStatus.SHIPPING).build()))
        .isEmpty();
  }

  @Test
  void holdsEverySessionPushWhereJagtShipsTheTask() {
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

    assertThat(
            clearance.sessionHold(TaskStateBuilder.of("proj", "/wt", TaskStatus.SHIPPING).build()))
        .contains(PushHold.JAGT_SHIPS);
  }
}
