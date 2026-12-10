package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SessionLaunchTest {

  private final ConfigService config = mock(ConfigService.class);
  private final StateService state = mock(StateService.class);
  private final AgentRuntime runtime = mock(AgentRuntime.class);
  private final SessionLaunch launch =
      new SessionLaunch(config, state, runtime, _ -> "credential check 'npm registry' fails");

  @Test
  void noSessionStartsWhileProjectCredentialFails() {
    TaskState task = TaskStateBuilder.of("shop", "/wt", TaskStatus.NEW).build();
    when(state.task("ABC-42")).thenReturn(Optional.of(task));

    assertThatThrownBy(() -> launch.prepare("ABC-42", Path.of("/wt"), null))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("npm registry");
    verifyNoInteractions(config, runtime);
  }
}
