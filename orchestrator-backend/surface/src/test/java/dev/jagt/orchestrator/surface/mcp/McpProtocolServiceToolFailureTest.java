package dev.jagt.orchestrator.surface.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.surface.mcp.tools.SessionTools;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class McpProtocolServiceToolFailureTest {

  private final JsonMapper mapper = new JsonMapper();

  @Test
  void rejectsToolCallWhenRequiredArgumentIsMissing(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of(
                new SessionTools(
                    mock(AgentSessions.class),
                    mock(SessionRelay.class),
                    mock(CommandService.class))));

    JsonNode response =
        protocol
            .handle(
                mapper.readTree(
                    "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\","
                        + "\"params\":{\"name\":\"write_task_context\",\"arguments\":{\"taskId\":"
                        + "\"X\"}}}"),
                null,
                true)
            .orElseThrow();

    JsonNode result = response.path("result");
    assertThat(result.path("isError").asBoolean()).isTrue();
    assertThat(result.path("content").get(0).path("text").asString())
        .contains("instructions")
        .contains("required");
  }

  @Test
  void namesTheFailureKindWhenTheCauseCarriesNoMessage() {
    StateService state = mock(StateService.class);
    when(state.findByWorktree(any())).thenThrow(new IllegalStateException());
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
                mapper.readTree("{\"jsonrpc\":\"2.0\",\"id\":5,\"method\":\"ping\"}"),
                "/nowhere",
                true)
            .orElseThrow()
            .path("error");

    assertThat(error.path("code").asInt()).isEqualTo(-32_603);
    assertThat(error.path("message").asString()).isEqualTo("IllegalStateException");
  }

  @Test
  void namesTheFailureKindWhenToolThrowsWithoutMessage(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    McpTools failing = new ThrowingMcpTools(new IllegalStateException());
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of(failing));

    JsonNode response =
        protocol
            .handle(
                mapper.readTree(
                    "{\"jsonrpc\":\"2.0\",\"id\":6,\"method\":\"tools/call\","
                        + "\"params\":{\"name\":\"boom\",\"arguments\":{}}}"),
                null,
                true)
            .orElseThrow();

    assertThat(response.path("result").path("content").get(0).path("text").asString())
        .endsWith(": IllegalStateException");
  }

  static Stream<RuntimeException> refusals() {
    return Stream.of(
        new IllegalArgumentException("CI_POLLING cannot be reported"),
        Refusal.byState("ship ABC-42 refused: round a1b2c3d4 untaken"));
  }

  @ParameterizedTest
  @MethodSource("refusals")
  void logsRefusalAsInfoBecauseTheCallerAlreadyHasTheAnswer(
      RuntimeException refusal, @TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    McpTools refusing = new ThrowingMcpTools(refusal);
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of(refusing));

    try (FakeLogCapture log = new FakeLogCapture(McpProtocolService.class)) {
      protocol.handle(
          mapper.readTree(
              "{\"jsonrpc\":\"2.0\",\"id\":8,\"method\":\"tools/call\","
                  + "\"params\":{\"name\":\"boom\",\"arguments\":{}}}"),
          null,
          true);

      assertThat(log.events())
          .filteredOn(event -> "mcp tool failed".equals(event.getMessage()))
          .extracting(ILoggingEvent::getLevel)
          .containsExactly(Level.INFO);
    }
  }

  @Test
  void tellsTheAgentFailedCallIsNotWorthRepeating(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    McpTools failing =
        new ThrowingMcpTools(new IllegalStateException("branch ABC-1 is checked out elsewhere"));
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of(failing));

    JsonNode result =
        protocol
            .handle(
                mapper.readTree(
                    "{\"jsonrpc\":\"2.0\",\"id\":7,\"method\":\"tools/call\","
                        + "\"params\":{\"name\":\"boom\",\"arguments\":{}}}"),
                null,
                true)
            .orElseThrow()
            .path("result");

    assertThat(result.path("isError").asBoolean()).isTrue();
    assertThat(result.path("structuredContent").path("category").asString()).isEqualTo("business");
    assertThat(result.path("structuredContent").path("retryable").asBoolean()).isFalse();
    assertThat(result.path("content").get(0).path("text").asString())
        .isEqualTo("Error (business, not retryable): branch ABC-1 is checked out elsewhere");
  }

  @Test
  void tellsTheAgentTransientFailureIsWorthRepeating(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    McpTools failing =
        new ThrowingMcpTools(new UncheckedIOException(new IOException("state.json locked")));
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of(failing));

    JsonNode result =
        protocol
            .handle(
                mapper.readTree(
                    "{\"jsonrpc\":\"2.0\",\"id\":7,\"method\":\"tools/call\","
                        + "\"params\":{\"name\":\"boom\",\"arguments\":{}}}"),
                null,
                true)
            .orElseThrow()
            .path("result");

    assertThat(result.path("structuredContent").path("retryable").asBoolean()).isTrue();
    assertThat(result.path("content").get(0).path("text").asString())
        .startsWith("Error (transient, retryable): ");
  }
}
