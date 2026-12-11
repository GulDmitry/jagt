package dev.jagt.orchestrator.service.plan;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.NewTaskWorktrees;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.task.TaskArtifacts;
import dev.jagt.orchestrator.service.worktree.RetiredWorktrees;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlanPlacementRefusalTest {

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class);
  private final NewTaskWorktrees worktrees = mock(NewTaskWorktrees.class);
  private final RetiredWorktrees retired = mock(RetiredWorktrees.class);
  private StateService state;
  private PlanPlacement placement;

  @BeforeEach
  void setUp() {
    state = stateService().withRoot(root).build();
    placement = new PlanPlacement(state, new TaskArtifacts(state), config, worktrees, retired);
    when(config.load()).thenReturn(ConfigFile.defaults());
  }

  @Test
  void placesNothingOfTaskThatAlreadyHoldsRepository() {
    state.putTask("ABC-9", TaskStateBuilder.of("api", "/wt", TaskStatus.PLAN_PENDING).build());

    boolean placed = placement.place("ABC-9");

    assertThat(placed).isFalse();
    verifyNoInteractions(worktrees);
  }

  @Test
  void refusesPlanThatChangesNoRepository() throws Exception {
    Path scratch = Files.createDirectories(root.resolve("scratch/ABC-9"));
    Files.writeString(
        scratch.resolve("plan.md"), "## Repositories\n- [unaffected: nothing to do] api\n");
    state.putTask(
        "ABC-9",
        TaskStateBuilder.of(null, null, TaskStatus.PLAN_PENDING)
            .repos(List.of(TaskRepo.of(null, scratch.toString())))
            .build());

    assertThatThrownBy(() -> placement.place("ABC-9")).isInstanceOf(Refusal.class);

    verifyNoInteractions(worktrees);
  }
}
