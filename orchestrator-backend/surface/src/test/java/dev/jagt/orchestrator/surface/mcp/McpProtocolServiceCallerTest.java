package dev.jagt.orchestrator.surface.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.surface.mcp.tools.DeployTools;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class McpProtocolServiceCallerTest {

  private final JsonMapper mapper = new JsonMapper();

  @Test
  void refusesAnUnknownCallersNotificationWithAnErrorCarryingNoId(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of());

    JsonNode response =
        protocol
            .handle(
                mapper.readTree("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}"),
                "/nowhere",
                false)
            .orElseThrow();

    assertThat(response.path("error").path("code").asInt())
        .isEqualTo(McpProtocolService.UNKNOWN_CALLER);
    assertThat(response.path("id").isNull()).isTrue();
  }

  @Test
  void countsAnyRequestFromWorktreeAsKeepAlive(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.lastActiveAt(1000))
            .ticket(tb -> tb.alias("a1"))
            .build());
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of());

    protocol.handle(
        mapper.readTree("{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"ping\"}"),
        root.toString(),
        false);

    assertThat(state.task("ABC-1").orElseThrow().standing().lastActiveAt()).isGreaterThan(1000);
  }

  @ParameterizedTest
  @CsvSource({"1000, 100000", "95000, 0"})
  void signsTheSessionCalledOnlyWhenTheKeepAliveWrites(
      long lastActive, long signedAt, @TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.lastActiveAt(lastActive))
            .ticket(tb -> tb.alias("a1"))
            .build());
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            Clock.fixed(Instant.ofEpochMilli(100_000), ZoneOffset.UTC),
            List.of());

    protocol.handle(
        mapper.readTree("{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"ping\"}"),
        root.toString(),
        false);

    assertThat(state.task("ABC-1").orElseThrow().work().session().movedAt()).isEqualTo(signedAt);
  }

  @Test
  void skipsKeepAliveRewriteWhenAgentWasActiveSecondsAgo(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    long freshTimestamp = new FakeClock().millis();
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.lastActiveAt(freshTimestamp))
            .ticket(tb -> tb.alias("a1"))
            .build());
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of());

    protocol.handle(
        mapper.readTree("{\"jsonrpc\":\"2.0\",\"id\":4,\"method\":\"ping\"}"),
        root.toString(),
        false);

    assertThat(state.task("ABC-1").orElseThrow().standing().lastActiveAt())
        .isEqualTo(freshTimestamp);
  }

  @Test
  void skipsKeepAliveRewriteWhenAgentWasActiveExactlyTheThrottleAgo(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.lastActiveAt(85_000))
            .ticket(tb -> tb.alias("a1"))
            .build());
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            Clock.fixed(Instant.ofEpochMilli(100_000), ZoneOffset.UTC),
            List.of());

    protocol.handle(
        mapper.readTree("{\"jsonrpc\":\"2.0\",\"id\":4,\"method\":\"ping\"}"),
        root.toString(),
        false);

    assertThat(state.task("ABC-1").orElseThrow().standing().lastActiveAt()).isEqualTo(85_000);
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = "/no/task/here")
  void refusesCallerThatIsNeitherTaskNorTheMaster(String cwd, @TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of(new DeployTools(mock(CommandService.class))));

    JsonNode response =
        protocol
            .handle(
                mapper.readTree(
                    "{\"jsonrpc\":\"2.0\",\"id\":10,\"method\":\"tools/call\","
                        + "\"params\":{\"name\":\"deploy_task\",\"arguments\":{\"taskId\":\"ABC-1"
                        + "\"}}}"),
                cwd,
                false)
            .orElseThrow();

    assertThat(response.path("error").path("code").asInt())
        .isEqualTo(McpProtocolService.UNKNOWN_CALLER);
    assertThat(response.path("id").asInt()).isEqualTo(10);
  }
}
