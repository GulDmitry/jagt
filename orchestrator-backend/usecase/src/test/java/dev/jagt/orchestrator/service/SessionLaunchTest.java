package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestAgentConfigBuilder.agentConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.usage.ModelTier;
import dev.jagt.orchestrator.testing.FakeRungProvisioning;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class SessionLaunchTest {

  private final ConfigService config = mock(ConfigService.class);
  private final StateService state = mock(StateService.class);
  private final AgentRuntime runtime = mock(AgentRuntime.class);
  private final StartGate fits = mock(StartGate.class);
  private final StartGate held = mock(StartGate.class);
  private final SessionLaunch launch =
      new SessionLaunch(config, state, runtime, held, new FakeRungProvisioning());

  @Test
  void noSessionStartsWhileTheGateHoldsTheStart() {
    TaskState task = TaskStateBuilder.of("shop", "/wt", TaskStatus.NEW).build();
    when(state.task("ABC-42")).thenReturn(Optional.of(task));
    when(held.blocked(Optional.of(task)))
        .thenReturn(Optional.of("credential check 'npm registry' fails"));

    assertThatThrownBy(() -> launch.prepare("ABC-42", Path.of("/wt"), null))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("npm registry");
    verifyNoInteractions(config, runtime);
  }

  @Test
  void provisionsTheRungsCliInEveryWorktreeOfTheTaskAndRecordsIt() {
    FakeRungProvisioning provisioning = new FakeRungProvisioning();
    SessionLaunch open = new SessionLaunch(config, state, runtime, fits, provisioning);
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
    when(config.load()).thenReturn(agentConfig().build());
    SessionLaunch open =
        new SessionLaunch(config, state, runtime, fits, new FakeRungProvisioning());

    Rung rung = open.prepare("ABC-42", Path.of("/wt"), new ModelTier(List.of("sonnet", "opus"), 0));

    assertThat(rung.model()).isEqualTo("sonnet");
  }

  @Test
  void recordsTheRungTheTaskStartedOnByItsIndexAndModel() {
    TaskState task =
        TaskStateBuilder.of("shop", "/wt", TaskStatus.NEW)
            .ticket(ticket -> ticket.trackerType("chore"))
            .build();
    when(state.task("ABC-42")).thenReturn(Optional.of(task));
    when(config.load()).thenReturn(agentConfig().withRoutes(Map.of("chore", 2)).build());
    SessionLaunch open =
        new SessionLaunch(config, state, runtime, fits, new FakeRungProvisioning());

    open.prepare("ABC-42", Path.of("/wt"), null);

    ArgumentCaptor<BiFunction<TaskReducer, TaskState, TaskState>> update = ArgumentCaptor.captor();
    verify(state).reduce(eq("ABC-42"), update.capture());
    TaskReducer reducer =
        new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});
    TaskState started = update.getValue().apply(reducer, task);
    assertThat(started.work().session().rung()).isEqualTo(new Session.StartRung(1, "sonnet"));
  }
}
