package dev.jagt.orchestrator.surface.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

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
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class McpProtocolServiceDiscoveryTest {

  private final JsonMapper mapper = new JsonMapper();

  @Test
  void offersSessionOnlyTheStatusesItMayReport(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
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
                    new CallerScope(state),
                    mock(Notifications.class))));

    JsonNode response =
        protocol
            .handle(
                mapper.readTree("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}"),
                null,
                true)
            .orElseThrow();

    JsonNode statusEnum =
        StreamSupport.stream(response.path("result").path("tools").spliterator(), false)
            .filter(tool -> "update_agent_status".equals(tool.path("name").asString()))
            .findFirst()
            .orElseThrow()
            .path("inputSchema")
            .path("properties")
            .path("status")
            .path("enum");
    assertThat(statusEnum)
        .extracting(JsonNode::asString)
        .containsExactly(
            "PLAN_PENDING", "IN_PROGRESS", "REVIEW_PENDING", "SHIPPING", "CI_POLLING", "CI_FAILED");
  }

  static Stream<Arguments> openSteps() {
    return Stream.of(
        arguments(Map.of(TaskStatus.CI_POLLING, Set.of(AgentReport.PLAIN)), List.of("CI_POLLING")),
        arguments(
            Map.of(),
            List.of(
                "PLAN_PENDING",
                "IN_PROGRESS",
                "REVIEW_PENDING",
                "SHIPPING",
                "CI_POLLING",
                "CI_FAILED")));
  }

  @ParameterizedTest
  @MethodSource("openSteps")
  void offersSessionTheStatusesItsOpenStepTakesAndEveryOneWhereNoStepNamesThem(
      Map<TaskStatus, Set<AgentReport>> allowed, List<String> offered, @TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .ticket(tb -> tb.alias("a1"))
            .build());
    OwnStatusReports ownReports = mock(OwnStatusReports.class);
    when(ownReports.allowed("ABC-1")).thenReturn(allowed);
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
                    ownReports,
                    new CallerScope(state),
                    mock(Notifications.class))));

    JsonNode statusEnum =
        StreamSupport.stream(
                protocol
                    .handle(
                        mapper.readTree("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}"),
                        root.toString(),
                        false)
                    .orElseThrow()
                    .path("result")
                    .path("tools")
                    .spliterator(),
                false)
            .filter(tool -> "update_agent_status".equals(tool.path("name").asString()))
            .findFirst()
            .orElseThrow()
            .path("inputSchema")
            .path("properties")
            .path("status")
            .path("enum");
    assertThat(statusEnum).extracting(JsonNode::asString).containsExactlyElementsOf(offered);
  }

  @Test
  void answersParseErrorWithJsonRpcCode32700(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of());

    JsonNode error = protocol.parseError("unexpected character");

    assertThat(error.path("error").path("code").asInt()).isEqualTo(-32_700);
  }

  @Test
  void answersAnInitializeWithTheProtocolVersionTheClientAsked(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of());

    JsonNode result =
        protocol
            .handle(
                mapper.readTree(
                    "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\","
                        + "\"params\":{\"protocolVersion\":\"2025-03-26\"}}"),
                null,
                true)
            .orElseThrow()
            .path("result");

    assertThat(result.path("protocolVersion").asString()).isEqualTo("2025-03-26");
    assertThat(result.path("serverInfo").path("name").asString()).isEqualTo("jagt-orchestrator");
  }

  @Test
  void reportsTheBuildVersionInTheInitializeAnswer(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of());

    JsonNode result =
        protocol
            .handle(
                mapper.readTree("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\"}"),
                null,
                true)
            .orElseThrow()
            .path("result");

    assertThat(result.path("serverInfo").path("version").asString()).isEqualTo("1.2.3");
  }

  @Test
  void answersMethodItDoesNotKnowWithMethodNotFound(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of());

    JsonNode error =
        protocol
            .handle(
                mapper.readTree("{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"resources/list\"}"),
                null,
                true)
            .orElseThrow()
            .path("error");

    assertThat(error.path("code").asInt()).isEqualTo(-32_601);
    assertThat(error.path("message").asString()).contains("resources/list");
  }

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
