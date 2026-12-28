package dev.jagt.orchestrator.capability.ship;

import static dev.jagt.orchestrator.service.TestProjectConfigBuilder.projectConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class ShipServiceReportTemplateTest {

  @TempDir private Path root;
  private ShipWorldModel world;

  @BeforeEach
  void taskReadyToShip() {
    world = ShipWorldModel.of(root);
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .ticket(tb -> tb.title("t"))
                .build());
  }

  @Test
  @Tag("scenario:protocol/a-ship-of-a-templated-project")
  void namesTemplateSectionsInOrderAndVerdictNoneWhereTheMasterReadNothing() {
    when(world.config().load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "demo",
                        projectConfig()
                            .withReportTemplate(List.of("Behaviour", "Risks"))
                            .build())));

    world.ships().ship("ABC-42");

    ArgumentCaptor<String> relayed = ArgumentCaptor.captor();
    verify(world.relay())
        .write(eq("ABC-42"), any(Step.class), relayed.capture(), any(SessionStanding.class));
    assertThat(relayed.getValue())
        .contains("in this order")
        .contains("Behaviour, Risks")
        .contains("\"Review verdict: none\"");
  }

  @Test
  @Tag("scenario:protocol/no-template")
  void namesNoSectionWhereTheProjectListsNoTemplate() {
    world.ships().ship("ABC-42");

    ArgumentCaptor<String> relayed = ArgumentCaptor.captor();
    verify(world.relay())
        .write(eq("ABC-42"), any(Step.class), relayed.capture(), any(SessionStanding.class));
    assertThat(relayed.getValue()).doesNotContain("Review verdict");
  }
}
