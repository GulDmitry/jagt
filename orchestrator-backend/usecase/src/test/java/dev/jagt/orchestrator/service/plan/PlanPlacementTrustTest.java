package dev.jagt.orchestrator.service.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.TestNewRepoBuilder;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlanPlacementTrustTest {

  @TempDir private Path root;
  private PlanPlacementWorldModel world;

  @BeforeEach
  void openWorld() {
    world = PlanPlacementWorldModel.of(root);
  }

  @Test
  void trustsTheGitStateOfTheWorktreesItWasPlacedIn() throws Exception {
    Path scratch = Files.createDirectories(root.resolve("scratch/ABC-9"));
    Files.writeString(scratch.resolve("plan.md"), "## Repositories\n- [changed] api\n");
    Files.createDirectories(root.resolve("ABC-9-api"));
    List<NewRepo> cut = List.of(TestNewRepoBuilder.api(root).build());
    when(world.worktrees().place(any(), any(), any()))
        .thenAnswer(call -> {
          Consumer<List<NewRepo>> registration = call.getArgument(2);
          registration.accept(cut);
          return cut;
        });
    GitTrust trust = GitTrust.of(Map.of("core.hooksPath", "hooks"));
    when(world.worktrees().trust(cut)).thenReturn(trust);
    world
        .state()
        .putTask(
            "ABC-9",
            TaskStateBuilder.of(null, null, TaskStatus.PLAN_PENDING)
                .repos(List.of(TaskRepo.of(null, scratch.toString())))
                .build());

    world.placement().place("ABC-9");

    assertThat(world.state().task("ABC-9").orElseThrow().gate().gitTrust()).isEqualTo(trust);
  }

  @Test
  void keepsTheTypedBaseBranchOfThePlacedTask() throws Exception {
    Path scratch = Files.createDirectories(root.resolve("scratch/ABC-9"));
    Files.writeString(scratch.resolve("plan.md"), "## Repositories\n- [changed] api\n");
    Files.createDirectories(root.resolve("ABC-9-api"));
    List<NewRepo> cut =
        List.of(TestNewRepoBuilder.api(root).withBaseBranch("feature/parent").build());
    when(world.worktrees().place(any(), any(), any()))
        .thenAnswer(call -> {
          Consumer<List<NewRepo>> registration = call.getArgument(2);
          registration.accept(cut);
          return cut;
        });
    world
        .state()
        .putTask(
            "ABC-9",
            TaskStateBuilder.of(null, null, TaskStatus.PLAN_PENDING)
                .repos(List.of(TaskRepo.of(null, scratch.toString())))
                .ticket(tb -> tb.baseBranch("origin/feature/parent"))
                .build());

    world.placement().place("ABC-9");

    assertThat(world.state().task("ABC-9").orElseThrow().ticket().baseBranch())
        .isEqualTo("feature/parent");
  }
}
