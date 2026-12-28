package dev.jagt.orchestrator.service.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TestProjectConfigBuilder;
import dev.jagt.orchestrator.service.TestStateServiceBuilder;
import dev.jagt.orchestrator.service.delivery.ShipModes;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.ProjectConfig.Setup.Dependencies;
import dev.jagt.orchestrator.testing.FakeReach;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MessageContextsReproductionTest {

  private final ConfigService configService = mock(ConfigService.class);

  @TempDir private Path root;

  private MessageContexts contexts;

  @BeforeEach
  void wireContexts() {
    StateService state = TestStateServiceBuilder.stateService().withRoot(root).build();
    contexts =
        new MessageContexts(
            state,
            configService,
            new PictureProblems(_ -> new Reading.Gone<>(), new FakeReach()),
            new ShipModes(configService));
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
  }

  @Test
  @Tag("scenario:protocol/a-project-that-reproduces")
  void refusesNoReproductionReportWhileProjectOfTheTaskReproduces() {
    ProjectConfig reproducing =
        TestProjectConfigBuilder.projectConfig()
            .withSetup(
                new ProjectConfig.Setup(
                    List.of(),
                    null,
                    List.of(),
                    List.of(),
                    null,
                    Dependencies.NONE,
                    List.of(),
                    true))
            .build();
    when(configService.load())
        .thenReturn(ConfigFile.defaults().withProjects(Map.of("proj", reproducing)));

    assertThat(contexts.contextFor("ABC-1").refused()).isEmpty();
  }

  @Test
  @Tag("scenario:protocol/a-project-that-does-not-reproduce")
  void refusesBothReproductionReportsWhileNoProjectOfTheTaskReproduces() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(Map.of("proj", TestProjectConfigBuilder.projectConfig().build())));

    assertThat(contexts.contextFor("ABC-1").refused())
        .containsOnlyKeys("reproduced", "not_reproducible");
  }
}
