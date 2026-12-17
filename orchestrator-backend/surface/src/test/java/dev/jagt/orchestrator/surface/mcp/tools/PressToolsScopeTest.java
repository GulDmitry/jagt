package dev.jagt.orchestrator.surface.mcp.tools;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.command.master.MasterPresses;
import dev.jagt.orchestrator.surface.mcp.ToolHandler;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class PressToolsScopeTest {

  @ParameterizedTest
  @ValueSource(strings = {"press_task", "run_command"})
  void refusesSubAgentPressingVerbOrCommand(String tool) {
    MasterPresses presses = mock(MasterPresses.class);
    FakeToolRegistry registered = new FakeToolRegistry();
    new PressTools(presses).declare(registered);
    ToolHandler handler = registered.handlers().get(tool);

    assertThatThrownBy(() ->
            Objects.requireNonNull(handler)
                .call(
                    new JsonMapper().readTree("{\"taskId\":\"ABC-1\",\"verb\":\"done\"}"),
                    "MINE-1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining(tool + " is root-only");
    verifyNoInteractions(presses);
  }

  @Test
  void letsTheMasterPressVerbOnTaskWithTheProjectItNames() {
    MasterPresses presses = mock(MasterPresses.class);
    when(presses.press("ABC-1", "remove-repo", "api", null)).thenReturn("removed api from ABC-1");
    FakeToolRegistry registered = new FakeToolRegistry();
    new PressTools(presses).declare(registered);
    ToolHandler handler = registered.handlers().get("press_task");

    String answered =
        Objects.requireNonNull(handler)
            .call(
                new JsonMapper()
                    .readTree(
                        "{\"taskId\":\"ABC-1\",\"verb\":\"remove-repo\",\"project\":\"api\"}"),
                null);

    assertThat(answered).isEqualTo("removed api from ABC-1");
  }

  @Test
  void refusesVerbNoTaskActionNames() {
    MasterPresses presses = mock(MasterPresses.class);
    FakeToolRegistry registered = new FakeToolRegistry();
    new PressTools(presses).declare(registered);
    ToolHandler handler = registered.handlers().get("press_task");

    assertThatThrownBy(() ->
            Objects.requireNonNull(handler)
                .call(
                    new JsonMapper().readTree("{\"taskId\":\"ABC-1\",\"verb\":\"explode\"}"), null))
        .isInstanceOf(IllegalArgumentException.class);
    verifyNoInteractions(presses);
  }

  @Test
  void letsTheMasterRunCommandNoTaskOwns() {
    MasterPresses presses = mock(MasterPresses.class);
    when(presses.run("stats", "today")).thenReturn("spent 3");
    FakeToolRegistry registered = new FakeToolRegistry();
    new PressTools(presses).declare(registered);
    ToolHandler handler = registered.handlers().get("run_command");

    String answered =
        Objects.requireNonNull(handler)
            .call(new JsonMapper().readTree("{\"verb\":\"stats\",\"tail\":\"today\"}"), null);

    assertThat(answered).isEqualTo("spent 3");
  }
}
