package dev.jagt.orchestrator.surface.mcp.tools;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TaskRetarget;
import dev.jagt.orchestrator.surface.mcp.ToolHandler;
import dev.jagt.orchestrator.surface.mcp.refusal.CallerScope;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class BranchToolsScopeTest {

  @Test
  void retargetsAnAgentsOwnTaskOntoTheBaseItNamed() {
    TaskRetarget retarget = mock(TaskRetarget.class);
    FakeToolRegistry registered = new FakeToolRegistry();
    new BranchTools(retarget, new CallerScope(mock(StateService.class))).declare(registered);
    ToolHandler handler = registered.handlers().get("retarget_task");
    when(retarget.retarget("MINE-1", "ABC-41")).thenReturn("retargeted MINE-1");

    String answered =
        Objects.requireNonNull(handler)
            .call(new JsonMapper().readTree("{\"branch\":\"ABC-41\"}"), "MINE-1");

    assertThat(answered).isEqualTo("retargeted MINE-1");
  }
}
