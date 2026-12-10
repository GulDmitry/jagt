package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.session.AgentRoles;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AgentWindowsTest {

  private final StateService state = mock(StateService.class);
  private final TaskWindows taskWindows = mock(TaskWindows.class);
  private final WindowScreen windowScreen = mock(WindowScreen.class);
  private final AgentRuntime runtime = mock(AgentRuntime.class);
  private final AgentRoles roles = mock(AgentRoles.class);
  private final AgentWindows windows =
      new AgentWindows(
          mock(ConfigService.class),
          state,
          taskWindows,
          windowScreen,
          runtime,
          roles,
          _ -> "credential check 'npm registry' fails");

  @Test
  void noSessionStartsWhileProjectCredentialFails() {
    TaskState task = TaskStateBuilder.of("shop", "/wt", TaskStatus.NEW).build();
    when(state.task("ABC-42")).thenReturn(Optional.of(task));

    assertThatThrownBy(() -> windows.openTab("ABC-42", "a1", Path.of("/wt"), LaunchMode.WORK, null))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("npm registry");
    verifyNoInteractions(taskWindows, windowScreen, runtime, roles);
  }
}
