package dev.jagt.orchestrator.capability.repo;

import static dev.jagt.orchestrator.capability.repo.TestRepoEngineBuilder.repoEngine;
import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.FlowEngine;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RemoveRepoCapabilityTest {
  private final RepoRemoval removal = mock(RepoRemoval.class);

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
        repoEngine().build(state, new RemoveRepoCapability(removal), mock(AgentPresence.class));

    String said = engine.run("ABC-7", TaskAction.REMOVE_REPO, "web");

    assertThat(said).isEqualTo("remove-repo ABC-7: web left the task");
    assertThat(state.task("ABC-7").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.REVIEWED);
  }

  @Test
  void refusesRemovalThatNamesNoProject() {
    assertThatThrownBy(() -> new RemoveRepoCapability(removal).run("ABC-7"))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("remove-repo <ticket> <project>");
  }

  @Test
  void refusesTheRemovalOnTaskHoldingOneRepositoryAndRunsNothing(@TempDir Path root) {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-7", aliasedTask("api", "/wt", TaskStatus.REVIEWED).build());
    FlowEngine engine =
        repoEngine().build(state, new RemoveRepoCapability(removal), mock(AgentPresence.class));

    assertThatThrownBy(() -> engine.run("ABC-7", TaskAction.REMOVE_REPO, "web"))
        .isInstanceOf(Refusal.class);

    verifyNoInteractions(removal);
  }
}
