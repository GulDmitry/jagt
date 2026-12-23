package dev.jagt.orchestrator.surface.mcp.tools;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.log.DebugReads;
import dev.jagt.orchestrator.service.log.ScreenReads;
import dev.jagt.orchestrator.surface.mcp.McpProtocolService;
import dev.jagt.orchestrator.surface.mcp.TestBuildPropertiesBuilder;
import dev.jagt.orchestrator.surface.mcp.TestStateServiceBuilder;
import dev.jagt.orchestrator.surface.ui.log.LogReads;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

class DebugToolsRefusalTest {

  @ParameterizedTest
  @CsvSource({
    "read_record, '{\"record\":\"stops\"}'",
    "read_transcript, '{\"taskId\":\"ABC-1\"}'",
    "read_screen, '{\"taskId\":\"ABC-1\"}'"
  })
  void refusesCallOfEachDebugReadBySubAgentAsPermission(
      String tool, String arguments, @TempDir Path root) {
    JsonMapper mapper = new JsonMapper();
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.lastActiveAt(new FakeClock().millis()))
            .ticket(tb -> tb.alias("a1"))
            .build());
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of(
                new DebugTools(
                    mock(LogReads.class), mock(DebugReads.class), mock(ScreenReads.class))));

    var result =
        protocol
            .handle(
                mapper.readTree(
                    "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/call\",\"params\":"
                        + "{\"name\":\""
                        + tool
                        + "\",\"arguments\":"
                        + arguments
                        + "}}"),
                root.toString(),
                false)
            .orElseThrow()
            .path("result");

    assertThat(result.path("structuredContent").path("category").asString())
        .isEqualTo("permission");
  }
}
