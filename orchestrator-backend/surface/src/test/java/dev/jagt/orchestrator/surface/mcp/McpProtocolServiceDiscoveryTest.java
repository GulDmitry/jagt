package dev.jagt.orchestrator.surface.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.report.MessageContexts;
import dev.jagt.orchestrator.service.report.OwnStatusReports;
import dev.jagt.orchestrator.surface.mcp.refusal.CallerScope;
import dev.jagt.orchestrator.surface.mcp.tools.CodeTools;
import dev.jagt.orchestrator.surface.mcp.tools.DeployTools;
import dev.jagt.orchestrator.surface.mcp.tools.StatusTools;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class McpProtocolServiceDiscoveryTest {

  private final JsonMapper mapper = new JsonMapper();

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void listsTaskNoToolThatWritesSharedBranchWhetherOrNotItPresentsTheMastersToken(
      boolean master, @TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .ticket(tb -> tb.alias("a1"))
            .build());
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of(new DeployTools(mock(CommandService.class))));

    JsonNode listed =
        protocol
            .handle(
                mapper.readTree("{\"jsonrpc\":\"2.0\",\"id\":8,\"method\":\"tools/list\"}"),
                root.toString(),
                master)
            .orElseThrow()
            .path("result")
            .path("tools");

    assertThat(listed).isEmpty();
  }

  @Test
  void listsTheMasterTheToolsThatWriteSharedBranchAsChangingSomething(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of(new DeployTools(mock(CommandService.class))));

    JsonNode listed =
        protocol
            .handle(
                mapper.readTree("{\"jsonrpc\":\"2.0\",\"id\":9,\"method\":\"tools/list\"}"),
                null,
                true)
            .orElseThrow()
            .path("result")
            .path("tools");

    assertThat(listed)
        .extracting(tool -> tool.path("name").asString())
        .containsExactly("deploy_task", "revert_task");
    assertThat(listed)
        .extracting(tool -> tool.path("annotations").path("readOnlyHint").asBoolean(true))
        .containsExactly(false, false);
  }

  @Test
  void marksEveryToolTaskSeesReadOnlySoReadOnlyClientLetsItReport(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .ticket(tb -> tb.alias("a1"))
            .build());
    CallerScope scope = new CallerScope(state);
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of(
                new StatusTools(
                    mock(AgentStatusReports.class),
                    mock(MessageContexts.class),
                    mock(OwnStatusReports.class),
                    scope,
                    mock(Notifications.class)),
                new CodeTools(mock(CommandService.class), scope),
                new DeployTools(mock(CommandService.class))));

    JsonNode listed =
        protocol
            .handle(
                mapper.readTree("{\"jsonrpc\":\"2.0\",\"id\":9,\"method\":\"tools/list\"}"),
                root.toString(),
                false)
            .orElseThrow()
            .path("result")
            .path("tools");

    assertThat(listed)
        .extracting(tool -> tool.path("name").asString())
        .containsExactlyInAnyOrder("update_agent_status", "notify_user", "open_code");
    assertThat(listed)
        .extracting(tool -> tool.path("annotations").path("readOnlyHint").asBoolean(false))
        .containsOnly(true);
  }
}
