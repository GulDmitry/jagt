package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeRungProvisioning;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class SessionLaunchWrittenLadderTest {

  private final ConfigService config = mock(ConfigService.class);
  private final StateService state = mock(StateService.class);
  private final AgentRuntime runtime = mock(AgentRuntime.class);
  private final StartGate fits = mock(StartGate.class);

  @Test
  @Tag("scenario:runtime/the-notes-or-the-config-name-a-model-or-another-rung-s-cli-runs")
  void startsOnTheFirstRungOfWrittenLadderThatNamesNoCli() throws Exception {
    TaskState task = TaskStateBuilder.of("shop", "/wt", TaskStatus.NEW).build();
    when(state.task("ABC-42")).thenReturn(Optional.of(task));
    when(config.load())
        .thenReturn(
            new JsonMapper()
                .readValue(
                    "{\"agent\": {\"tiers\": [{\"model\": \"haiku\"}, {\"model\": \"sonnet\"}]}}",
                    ConfigFile.class));
    SessionLaunch open =
        new SessionLaunch(config, state, runtime, fits, new FakeRungProvisioning());

    Rung rung = open.prepare("ABC-42", Path.of("/wt"), null);

    assertThat(rung).isEqualTo(new Rung("", "haiku", ""));
  }
}
