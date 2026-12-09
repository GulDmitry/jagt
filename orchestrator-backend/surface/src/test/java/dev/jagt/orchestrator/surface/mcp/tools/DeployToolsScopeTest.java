package dev.jagt.orchestrator.surface.mcp.tools;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.surface.mcp.ToolHandler;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class DeployToolsScopeTest {

  @ParameterizedTest
  @ValueSource(strings = {"deploy_task", "revert_task"})
  void refusesSubAgentReachingForTheToolsThatWriteSharedBranch(String tool) {
    CommandService commands = mock(CommandService.class);
    FakeToolRegistry registered = new FakeToolRegistry();
    new DeployTools(commands).declare(registered);
    ToolHandler handler = registered.handlers().get(tool);

    assertThatThrownBy(() ->
            Objects.requireNonNull(handler)
                .call(new JsonMapper().readTree("{\"taskId\":\"ABC-1\"}"), "ABC-1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining(tool + " is root-only");
    verifyNoInteractions(commands);
  }

  @Test
  void letsTheMasterDeployBecauseItRunsInNoWorktree() {
    CommandService commands = mock(CommandService.class);
    FakeToolRegistry registered = new FakeToolRegistry();
    new DeployTools(commands).declare(registered);
    ToolHandler handler = registered.handlers().get("deploy_task");
    when(commands.execute("ABC-1", TaskAction.DEPLOY)).thenReturn("deployed ABC-1");

    String answered =
        Objects.requireNonNull(handler)
            .call(new JsonMapper().readTree("{\"taskId\":\"ABC-1\"}"), null);

    assertThat(answered).isEqualTo("deployed ABC-1");
  }

  @Test
  void letsTheMasterRevertDeployBecauseItRunsInNoWorktree() {
    CommandService commands = mock(CommandService.class);
    FakeToolRegistry registered = new FakeToolRegistry();
    new DeployTools(commands).declare(registered);
    ToolHandler handler = registered.handlers().get("revert_task");
    when(commands.execute("ABC-1", TaskAction.REVERT)).thenReturn("reverted ABC-1");

    String answered =
        Objects.requireNonNull(handler)
            .call(new JsonMapper().readTree("{\"taskId\":\"ABC-1\"}"), null);

    assertThat(answered).isEqualTo("reverted ABC-1");
  }
}
