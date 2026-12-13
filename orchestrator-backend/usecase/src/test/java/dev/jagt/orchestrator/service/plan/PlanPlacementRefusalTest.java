package dev.jagt.orchestrator.service.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;

import dev.jagt.orchestrator.flow.view.Refusal;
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
  private PlanPlacementWorldModel world;

  @BeforeEach
  void openWorld() {
    world = PlanPlacementWorldModel.of(root);
  }

  @Test
  void placesNothingOfTaskThatAlreadyHoldsRepository() {
    world
        .state()
        .putTask("ABC-9", TaskStateBuilder.of("api", "/wt", TaskStatus.PLAN_PENDING).build());

    boolean placed = world.placement().place("ABC-9");

    assertThat(placed).isFalse();
    verifyNoInteractions(world.worktrees());
  }

  @Test
  void refusesPlanThatChangesNoRepository() throws Exception {
    Path scratch = Files.createDirectories(root.resolve("scratch/ABC-9"));
    Files.writeString(
        scratch.resolve("plan.md"), "## Repositories\n- [unaffected: nothing to do] api\n");
    world
        .state()
        .putTask(
            "ABC-9",
            TaskStateBuilder.of(null, null, TaskStatus.PLAN_PENDING)
                .repos(List.of(TaskRepo.of(null, scratch.toString())))
                .build());

    assertThatThrownBy(() -> world.placement().place("ABC-9")).isInstanceOf(Refusal.class);

    verifyNoInteractions(world.worktrees());
  }
}
