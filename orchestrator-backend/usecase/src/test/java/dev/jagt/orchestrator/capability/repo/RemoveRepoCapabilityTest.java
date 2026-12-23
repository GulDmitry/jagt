package dev.jagt.orchestrator.capability.repo;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FactSources;
import dev.jagt.orchestrator.flow.FlowEngine;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.capability.Capabilities;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RemoveRepoCapabilityTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  private final RepoRemoval removal = mock(RepoRemoval.class);

  private final FactSources sources =
      new FactSources(
          mock(AgentPresence.class),
          _ -> false,
          _ -> Optional.empty(),
          _ -> false,
          () -> ActionOrigin.BOARD,
          _ -> Optional.empty(),
          _ -> Facts.Reach.defaults());

  @Test
  void keepsTheTaskMessageAndTellsTheHumanWhenTheRepositoryLeft() {
    when(removal.remove("ABC-7", "web")).thenReturn("remove-repo ABC-7: web left the task");

    Outcome outcome = new RemoveRepoCapability(removal).run("ABC-7", "web");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.RELAYED);
    assertThat(outcome.message()).isEqualTo("remove-repo ABC-7: web left the task");
  }

  @Test
  void refusesWithTheCauseAndWritesNoStampWhenTheCloseFailed() {
    IllegalStateException refused =
        new PortFailure("the host did not close the request of web: no permission");
    when(removal.remove("ABC-7", "web")).thenThrow(refused);

    Outcome outcome = new RemoveRepoCapability(removal).run("ABC-7", "web");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.PARTIAL);
    assertThat(outcome.message())
        .isEqualTo(
            "remove-repo ABC-7 failed: the host did not close the request of web: no permission");
    assertThat(outcome.stamp()).isNull();
    assertThat(outcome.cause()).isSameAs(refused);
  }

  @Test
  void refusesRemovalThatNamesNoProject() {
    assertThatThrownBy(() -> new RemoveRepoCapability(removal).run("ABC-7"))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("remove-repo <ticket> <project>");
  }

  @Test
  void leavesTheStatusWhereItIsWhenRepositoryOfAnOpenRoundIsRemoved(@TempDir Path root) {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-7",
        TaskStateBuilder.of(null, null, TaskStatus.REVIEWED)
            .repos(List.of(TaskRepo.of("api", "/wt"), TaskRepo.of("web", "/wt2")))
            .standing(sb -> sb.message("waiting for the review"))
            .ticket(tb -> tb.alias("a1"))
            .build());
    when(removal.remove("ABC-7", "web")).thenReturn("remove-repo ABC-7: web left the task");
    FlowEngine engine =
        new FlowEngine(
            state,
            new Capabilities(List.of(new RemoveRepoCapability(removal)), List.of()),
            sources,
            new FakeClock(),
            rules);

    String said = engine.run("ABC-7", TaskAction.REMOVE_REPO, "web");

    assertThat(said).isEqualTo("remove-repo ABC-7: web left the task");
    assertThat(state.task("ABC-7").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.REVIEWED);
  }

  @Test
  void refusesTheRemovalOnTaskHoldingOneRepositoryAndRunsNothing(@TempDir Path root) {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-7", aliasedTask("api", "/wt", TaskStatus.REVIEWED).build());
    FlowEngine engine =
        new FlowEngine(
            state,
            new Capabilities(List.of(new RemoveRepoCapability(removal)), List.of()),
            sources,
            new FakeClock(),
            rules);

    assertThatThrownBy(() -> engine.run("ABC-7", TaskAction.REMOVE_REPO, "web"))
        .isInstanceOf(Refusal.class);

    verifyNoInteractions(removal);
  }
}
