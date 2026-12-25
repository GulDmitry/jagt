package dev.jagt.orchestrator.surface.mcp.tools;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.surface.mcp.ToolHandler;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class SessionToolsScopeTest {

  @ParameterizedTest
  @ValueSource(strings = {"write_task_context", "open_task_tab", "close_task_tab", "focus_task"})
  void refusesSubAgentDrivingEvenItsOwnSession(String tool) {
    AgentSessions sessions = mock(AgentSessions.class);
    SessionRelay relay = mock(SessionRelay.class);
    FakeToolRegistry registered = new FakeToolRegistry();
    new SessionTools(sessions, relay, mock(CommandService.class)).declare(registered);
    ToolHandler handler = registered.handlers().get(tool);

    assertThatThrownBy(() ->
            Objects.requireNonNull(handler)
                .call(
                    new JsonMapper()
                        .readTree("{\"taskId\":\"MINE-1\",\"instructions\":\"commit and push\"}"),
                    "MINE-1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining(tool + " is root-only");
    verifyNoInteractions(sessions, relay);
  }

  @Test
  void focusesTaskThroughTheCommandGate() {
    AgentSessions sessions = mock(AgentSessions.class);
    CommandService commands = mock(CommandService.class);
    FakeToolRegistry registered = new FakeToolRegistry();
    new SessionTools(sessions, mock(SessionRelay.class), commands).declare(registered);
    ToolHandler handler = registered.handlers().get("focus_task");
    when(commands.execute("ABC-1", TaskAction.FOCUS)).thenReturn("focused ABC-1");

    String answered =
        Objects.requireNonNull(handler)
            .call(new JsonMapper().readTree("{\"taskId\":\"ABC-1\"}"), null);

    assertThat(answered).isEqualTo("focused ABC-1");
    verifyNoInteractions(sessions);
  }

  @Test
  void opensTaskTabInTheModeTheMasterNamed() {
    AgentSessions sessions = mock(AgentSessions.class);
    when(sessions.openTaskTab("ABC-1", "plan")).thenReturn("tab open for ABC-1");
    FakeToolRegistry registered = new FakeToolRegistry();
    new SessionTools(sessions, mock(SessionRelay.class), mock(CommandService.class))
        .declare(registered);
    ToolHandler handler = registered.handlers().get("open_task_tab");

    String answered =
        Objects.requireNonNull(handler)
            .call(new JsonMapper().readTree("{\"taskId\":\"ABC-1\",\"mode\":\"plan\"}"), null);

    assertThat(answered).isEqualTo("tab open for ABC-1");
  }

  @Test
  void closesTaskTabForTheMaster() {
    AgentSessions sessions = mock(AgentSessions.class);
    when(sessions.closeTaskTab("ABC-1")).thenReturn("tab closed for ABC-1");
    FakeToolRegistry registered = new FakeToolRegistry();
    new SessionTools(sessions, mock(SessionRelay.class), mock(CommandService.class))
        .declare(registered);
    ToolHandler handler = registered.handlers().get("close_task_tab");

    String answered =
        Objects.requireNonNull(handler)
            .call(new JsonMapper().readTree("{\"taskId\":\"ABC-1\"}"), null);

    assertThat(answered).isEqualTo("tab closed for ABC-1");
  }

  @Test
  void writesTheInstructionsTheMasterGaveToTheTasksContext() {
    SessionRelay relay = mock(SessionRelay.class);
    when(relay.writeTaskContext("ABC-1", "commit and push"))
        .thenReturn("context written for ABC-1");
    FakeToolRegistry registered = new FakeToolRegistry();
    new SessionTools(mock(AgentSessions.class), relay, mock(CommandService.class))
        .declare(registered);
    ToolHandler handler = registered.handlers().get("write_task_context");

    String answered =
        Objects.requireNonNull(handler)
            .call(
                new JsonMapper()
                    .readTree("{\"taskId\":\"ABC-1\",\"instructions\":\"commit and push\"}"),
                null);

    assertThat(answered).isEqualTo("context written for ABC-1");
  }
}
