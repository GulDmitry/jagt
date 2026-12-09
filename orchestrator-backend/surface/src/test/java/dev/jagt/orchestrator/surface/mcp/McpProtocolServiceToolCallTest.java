package dev.jagt.orchestrator.surface.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.message.NoArguments;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.report.MessageContexts;
import dev.jagt.orchestrator.service.report.OwnStatusReports;
import dev.jagt.orchestrator.surface.mcp.refusal.CallerScope;
import dev.jagt.orchestrator.surface.mcp.tools.DeployTools;
import dev.jagt.orchestrator.surface.mcp.tools.StatusTools;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class McpProtocolServiceToolCallTest {

  private final JsonMapper mapper = new JsonMapper();

  @Test
  void recordsCallPresentingOnlyTheMasterTokenAsTheRootsOwn(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    AtomicReference<ActionOrigin> seen = new AtomicReference<>();
    MessageHandler<NoArguments> moved =
        (_, _) -> {
          seen.set(OriginContext.current());
          return "moved";
        };
    McpTools moving =
        tools ->
            tools.tool(
                "move",
                Audience.ANYONE,
                Effect.CHANGES,
                NoArguments.schema("moves"),
                NoArguments.class,
                (_, _) -> MessageContext.NONE,
                moved);
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of(moving));

    protocol.handle(
        mapper.readTree(
            "{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"move\",\"arguments\":{}}}"),
        null,
        true);

    assertThat(seen.get()).isEqualTo(ActionOrigin.ROOT);
  }

  @Test
  void logsSessionsCallWithItsArgumentsAndTheTurnItAnswers(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(w -> w.withTurn(Turn.none().relayed("ship", "d1", "", 0))));
    McpTools noting = new AnsweringMcpTools("note", Effect.REPORTS, "notes", "noted");
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of(noting));

    try (FakeLogCapture log = new FakeLogCapture(McpProtocolService.class)) {
      protocol.handle(
          mapper.readTree(
              "{\"jsonrpc\":\"2.0\",\"id\":9,\"method\":\"tools/call\","
                  + "\"params\":{\"name\":\"note\",\"arguments\":{\"why\":\"pushed\"}}}"),
          "/wt/ABC-1-proj",
          false);

      assertThat(log.events())
          .filteredOn(event -> "mcp tool called".equals(event.getMessage()))
          .singleElement()
          .satisfies(event ->
              assertThat(event.getKeyValuePairs())
                  .extracting(pair -> pair.key + "=" + pair.value)
                  .containsExactly(
                      "task=ABC-1",
                      "tool=note",
                      "turn=1",
                      "step=ship",
                      "arguments={\"why\":\"pushed\"}"));
    }
  }

  @Test
  void answersWhatToolReturnedAsTheTextOfItsResult(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    McpTools echoing = new AnsweringMcpTools("echo", Effect.CHANGES, "answers", "all done");
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of(echoing));

    JsonNode result =
        protocol
            .handle(
                mapper.readTree(
                    "{\"jsonrpc\":\"2.0\",\"id\":9,\"method\":\"tools/call\","
                        + "\"params\":{\"name\":\"echo\",\"arguments\":{}}}"),
                null,
                true)
            .orElseThrow()
            .path("result");

    assertThat(result.path("content").get(0).path("text").asString()).isEqualTo("all done");
  }

  @Test
  void answersAnUnknownToolWithTheToolsThisCallerHas(@TempDir Path root) {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.lastActiveAt(new FakeClock().millis()))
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
                new DeployTools(mock(CommandService.class)),
                new StatusTools(
                    mock(AgentStatusReports.class),
                    mock(MessageContexts.class),
                    mock(OwnStatusReports.class),
                    scope,
                    mock(Notifications.class))));

    String text =
        protocol
            .handle(
                mapper.readTree(
                    "{\"jsonrpc\":\"2.0\",\"id\":11,\"method\":\"tools/call\","
                        + "\"params\":{\"name\":\"report_status\",\"arguments\":{}}}"),
                root.toString(),
                false)
            .orElseThrow()
            .path("result")
            .path("content")
            .get(0)
            .path("text")
            .asString();

    assertThat(text)
        .endsWith("Unknown tool: report_status. Yours: update_agent_status, notify_user");
  }
}
