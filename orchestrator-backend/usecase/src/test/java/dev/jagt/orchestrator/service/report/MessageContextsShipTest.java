package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.TestProjectConfigBuilder.projectConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TestStateServiceBuilder;
import dev.jagt.orchestrator.service.delivery.ShipModes;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.ShipConfig;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.testing.FakeReach;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MessageContextsShipTest {

  private final ConfigService configService = mock(ConfigService.class);

  @TempDir private Path root;

  private MessageContexts contexts;

  @BeforeEach
  void taskInProgress() {
    StateService state = TestStateServiceBuilder.stateService().withRoot(root).build();
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    contexts =
        new MessageContexts(
            state,
            configService,
            new PictureProblems(_ -> new Reading.Gone<>(), new FakeReach()),
            new ShipModes(configService));
  }

  @Test
  @Tag("scenario:protocol/ci-polling-without-a-request-a-question-without-a-message")
  void leavesTheRequestToJagtWhenEveryRepositoryOfTheTaskShipsByJagt() {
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

    assertThat(contexts.contextFor("ABC-1").jagtOpensRequest()).isTrue();
  }

  @Test
  void leavesTheRequestToTheSessionWhereTheProjectShipsBySession() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(Map.of("proj", projectConfig().withCodeHost("github").build())));

    assertThat(contexts.contextFor("ABC-1").jagtOpensRequest()).isFalse();
  }
}
