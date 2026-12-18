package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.usage.ModelTier;
import dev.jagt.orchestrator.testing.FakeRungProvisioning;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SessionLaunchTest {

  private final ConfigService config = mock(ConfigService.class);
  private final StateService state = mock(StateService.class);
  private final AgentRuntime runtime = mock(AgentRuntime.class);
  private final SessionLaunch launch =
      new SessionLaunch(
          config,
          state,
          runtime,
          _ -> "credential check 'npm registry' fails",
          new FakeRungProvisioning());

  @Test
  void noSessionStartsWhileProjectCredentialFails() {
    TaskState task = TaskStateBuilder.of("shop", "/wt", TaskStatus.NEW).build();
    when(state.task("ABC-42")).thenReturn(Optional.of(task));

    assertThatThrownBy(() -> launch.prepare("ABC-42", Path.of("/wt"), null))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("npm registry");
    verifyNoInteractions(config, runtime);
  }

  @Test
  void provisionsTheRungsCliInEveryWorktreeOfTheTaskAndRecordsIt() {
    FakeRungProvisioning provisioning = new FakeRungProvisioning();
    SessionLaunch open = new SessionLaunch(config, state, runtime, _ -> null, provisioning);
    TaskState task =
        TaskStateBuilder.of("shop", "/wt", TaskStatus.IN_PROGRESS)
            .repos(List.of(TaskRepo.of("shop", "/wt"), TaskRepo.of("api", "/wt-api")))
            .build();
    when(state.task("ABC-42")).thenReturn(Optional.of(task));
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withAgent(
                    ConfigFile.AgentConfig.defaults()
                        .withSelection(
                            new ConfigFile.AgentConfig.Models(
                                null, List.of(new Rung("codex", "gpt", "")), null))));

    Rung rung = open.prepare("ABC-42", Path.of("/wt"), null);

    assertThat(rung.cli()).isEqualTo("codex");
    assertThat(provisioning.worktrees())
        .containsExactly(List.of(Path.of("/wt"), Path.of("/wt-api")));
  }

  @Test
  void startsLiftedTierOnTheRungItWasCutFrom() {
    TaskState task = TaskStateBuilder.of("shop", "/wt", TaskStatus.IN_PROGRESS).build();
    when(state.task("ABC-42")).thenReturn(Optional.of(task));
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withAgent(
                    ConfigFile.AgentConfig.defaults()
                        .withSelection(
                            new ConfigFile.AgentConfig.Models(
                                null,
                                List.of(
                                    new Rung("", "haiku", ""),
                                    new Rung("", "sonnet", ""),
                                    new Rung("", "opus", "")),
                                null))));
    SessionLaunch open =
        new SessionLaunch(config, state, runtime, _ -> null, new FakeRungProvisioning());

    Rung rung = open.prepare("ABC-42", Path.of("/wt"), new ModelTier(List.of("sonnet", "opus"), 0));

    assertThat(rung.model()).isEqualTo("sonnet");
  }
}
