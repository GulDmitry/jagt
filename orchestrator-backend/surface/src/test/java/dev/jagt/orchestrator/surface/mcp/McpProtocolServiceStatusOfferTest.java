package dev.jagt.orchestrator.surface.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.report.MessageContexts;
import dev.jagt.orchestrator.service.report.OwnStatusReports;
import dev.jagt.orchestrator.surface.mcp.refusal.CallerScope;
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
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class McpProtocolServiceStatusOfferTest {

  private final JsonMapper mapper = new JsonMapper();

  static Stream<Arguments> openSteps() {
    List<String> everyStatus =
        List.of(
            "PLAN_PENDING", "IN_PROGRESS", "REVIEW_PENDING", "SHIPPING", "CI_POLLING", "CI_FAILED");
    Map<TaskStatus, Set<AgentReport>> pollingOnly =
        Map.of(TaskStatus.CI_POLLING, Set.of(AgentReport.PLAIN));
    return Stream.of(
        arguments(true, pollingOnly, everyStatus),
        arguments(false, pollingOnly, List.of("CI_POLLING")),
        arguments(false, Map.of(), everyStatus));
  }

  @ParameterizedTest
  @MethodSource("openSteps")
  void offersSessionTheStatusesItsOpenStepTakesAndEveryOneToTheMasterOrWhereNoStepNamesThem(
      boolean master,
      Map<TaskStatus, Set<AgentReport>> allowed,
      List<String> offered,
      @TempDir Path root) {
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
                        master ? null : root.toString(),
                        master)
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
}
