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
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class RefreshToolsScopeTest {

  @Test
  void refreshesAnAgentsOwnTaskFilesThroughTheCommandGate() {
    CommandService commands = mock(CommandService.class);
    FakeToolRegistry registered = new FakeToolRegistry();
    StateService state = mock(StateService.class);
    when(state.canonicalTaskId("MINE-1")).thenReturn("MINE-1");
    new RefreshTools(commands, new CallerScope(state)).declare(registered);
    ToolHandler handler = registered.handlers().get("refresh_files");
    when(commands.execute("MINE-1", TaskAction.REFRESH)).thenReturn("refresh MINE-1: finished");

    String answered =
        Objects.requireNonNull(handler)
            .call(new JsonMapper().readTree("{\"taskId\":\"MINE-1\"}"), "MINE-1");

    assertThat(answered).isEqualTo("refresh MINE-1: finished");
  }
}
