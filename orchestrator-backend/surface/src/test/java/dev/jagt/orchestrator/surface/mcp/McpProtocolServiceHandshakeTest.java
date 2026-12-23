package dev.jagt.orchestrator.surface.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class McpProtocolServiceHandshakeTest {

  private final JsonMapper mapper = new JsonMapper();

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
}
