package dev.jagt.orchestrator.surface.mcp.tools;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.surface.mcp.ToolHandler;
import dev.jagt.orchestrator.surface.mcp.refusal.CallerScope;
import java.util.Objects;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

class CodeToolsScopeTest {

  @ParameterizedTest
  @CsvSource({"diff, DIFF", "project, CODE"})
  void opensAnAgentsOwnTaskInTheEditorThroughTheCommandGate(String mode, TaskAction action) {
    CommandService commands = mock(CommandService.class);
    FakeToolRegistry registered = new FakeToolRegistry();
    new CodeTools(commands, new CallerScope(mock(StateService.class))).declare(registered);
    ToolHandler handler = registered.handlers().get("open_code");
    when(commands.execute("MINE-1", action)).thenReturn("opened MINE-1");

    String answered =
        Objects.requireNonNull(handler)
            .call(new JsonMapper().readTree("{\"mode\":\"" + mode + "\"}"), "MINE-1");

    assertThat(answered).isEqualTo("opened MINE-1");
  }
}
