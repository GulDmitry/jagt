package dev.jagt.orchestrator.surface.mcp.tools;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.TaskProvisioning;
import dev.jagt.orchestrator.service.reach.LostReaches;
import dev.jagt.orchestrator.service.task.TaskViews;
import dev.jagt.orchestrator.surface.mcp.ToolHandler;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class TaskLifecycleToolsScopeTest {

  @Test
  void offersNoToolThatClosesTask() {
    FakeToolRegistry registered = new FakeToolRegistry();
    new TaskLifecycleTools(
            mock(TaskProvisioning.class),
            mock(TaskViews.class),
            mock(ConfigService.class),
            mock(LostReaches.class))
        .declare(registered);
    Map<String, ToolHandler> tools = registered.handlers();

    assertThat(tools).doesNotContainKey("remove_task");
  }

  @Test
  void refusesSubAgentCreatingTask() {
    TaskProvisioning provisioning = mock(TaskProvisioning.class);
    FakeToolRegistry registered = new FakeToolRegistry();
    new TaskLifecycleTools(
            provisioning, mock(TaskViews.class), mock(ConfigService.class), mock(LostReaches.class))
        .declare(registered);
    ToolHandler handler = registered.handlers().get("initialize_task");

    assertThatThrownBy(() ->
            Objects.requireNonNull(handler)
                .call(
                    new JsonMapper().readTree("{\"taskId\":\"ABC-2\",\"projectKey\":\"demo\"}"),
                    "ABC-1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("initialize_task is root-only");
    verifyNoInteractions(provisioning);
  }

  @Test
  void tellsTheMasterWhatEachConfiguredProjectIsAndWhichLabelsPlaceAnItemInIt() {
    ConfigService config = mock(ConfigService.class);
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "api",
                        new ProjectConfig(
                            new ProjectConfig.Repository(
                                "/api",
                                List.of("backend"),
                                "the order API",
                                List.of(),
                                List.of(),
                                null,
                                null,
                                null),
                            new ProjectConfig.Branches("origin/main", "dev", null, Map.of()),
                            ProjectConfig.CodeHost.defaults(),
                            new ProjectConfig.Verify(List.of(), null, List.of()),
                            ProjectConfig.Setup.NONE))));
    FakeToolRegistry registered = new FakeToolRegistry();
    new TaskLifecycleTools(
            mock(TaskProvisioning.class), mock(TaskViews.class), config, mock(LostReaches.class))
        .declare(registered);
    ToolHandler handler = registered.handlers().get("list_projects");

    Object listed = Objects.requireNonNull(handler).call(new JsonMapper().readTree("{}"), null);

    assertThat(listed.toString()).contains("api: the order API — labels [backend]");
  }

  @Test
  void listsEveryTaskForTheMaster() {
    TaskViews taskViews = mock(TaskViews.class);
    when(taskViews.listing()).thenReturn("ABC-1 IN_PROGRESS");
    LostReaches lostReaches = mock(LostReaches.class);
    when(lostReaches.section()).thenReturn("\nproject=app seam=gh");
    FakeToolRegistry registered = new FakeToolRegistry();
    new TaskLifecycleTools(
            mock(TaskProvisioning.class), taskViews, mock(ConfigService.class), lostReaches)
        .declare(registered);
    ToolHandler handler = registered.handlers().get("list_tasks");

    String answered = Objects.requireNonNull(handler).call(new JsonMapper().readTree("{}"), null);

    assertThat(answered).isEqualTo("ABC-1 IN_PROGRESS\nproject=app seam=gh");
  }

  @Test
  void initializesTaskForTheMasterAndAnswersWhatProvisioningSaid() {
    TaskProvisioning provisioning = mock(TaskProvisioning.class);
    when(provisioning.initializeTask(any())).thenReturn("ABC-2 initialized");
    FakeToolRegistry registered = new FakeToolRegistry();
    new TaskLifecycleTools(
            provisioning, mock(TaskViews.class), mock(ConfigService.class), mock(LostReaches.class))
        .declare(registered);
    ToolHandler handler = registered.handlers().get("initialize_task");

    String answered =
        Objects.requireNonNull(handler)
            .call(
                new JsonMapper()
                    .readTree(
                        "{\"taskId\":\"ABC-2\",\"projectKey\":\"demo\",\"why\":\"user asked for"
                            + " ABC-2\"}"),
                null);

    assertThat(answered).isEqualTo("ABC-2 initialized");
  }

  @Test
  void refusesSubAgentListingEveryTask() {
    TaskViews taskViews = mock(TaskViews.class);
    FakeToolRegistry registered = new FakeToolRegistry();
    new TaskLifecycleTools(
            mock(TaskProvisioning.class),
            taskViews,
            mock(ConfigService.class),
            mock(LostReaches.class))
        .declare(registered);
    ToolHandler handler = registered.handlers().get("list_tasks");

    assertThatThrownBy(() ->
            Objects.requireNonNull(handler)
                .call(new JsonMapper().readTree("{\"taskId\":\"MINE-1\"}"), "MINE-1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("list_tasks is root-only");
    verifyNoInteractions(taskViews);
  }
}
