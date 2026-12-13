package dev.jagt.orchestrator.service.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.TestNewRepoBuilder;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class PlanPlacementTest {

  @TempDir private Path root;
  private PlanPlacementWorldModel world;

  @BeforeEach
  void openWorld() {
    world = PlanPlacementWorldModel.of(root);
  }

  @Test
  void placesTheTaskInTheRepositoriesItsPlanChangesAndCarriesItsDocumentsOver() throws Exception {
    Path scratch = Files.createDirectories(root.resolve("scratch/ABC-9"));
    Files.writeString(
        scratch.resolve("plan.md"),
        "## Repositories\n- [changed] api\n- [unaffected: no UI] docs\n- [changed] web\n");
    Files.writeString(scratch.resolve("task_request.md"), "split the mailer");
    Files.createDirectories(root.resolve("ABC-9-api"));
    List<NewRepo> cut =
        List.of(TestNewRepoBuilder.api(root).build(), TestNewRepoBuilder.web(root).build());
    when(world.worktrees().place(any(), any(), any()))
        .thenAnswer(call -> {
          Consumer<List<NewRepo>> registration = call.getArgument(2);
          registration.accept(cut);
          return cut;
        });
    TaskRepo scratchRepo = TaskRepo.of(null, scratch.toString());
    world
        .state()
        .putTask(
            "ABC-9",
            TaskStateBuilder.of(null, null, TaskStatus.PLAN_PENDING)
                .repos(List.of(scratchRepo))
                .ticket(tb -> tb.title("Mailer"))
                .build());

    boolean placed = world.placement().place("ABC-9");

    assertThat(placed).isTrue();
    ArgumentCaptor<NewTask> request = ArgumentCaptor.forClass(NewTask.class);
    verify(world.worktrees()).place(request.capture(), any(), any());
    assertThat(request.getValue().projectKeys()).containsExactly("api", "web");
    assertThat(request.getValue().title()).isEqualTo("Mailer");
    assertThat(world.state().task("ABC-9").orElseThrow().placement().projects())
        .containsExactly("api", "web");
    assertThat(root.resolve("ABC-9-api/plan.md")).content().contains("- [changed] web");
    assertThat(root.resolve("ABC-9-api/task_request.md")).hasContent("split the mailer");
    verify(world.retired()).remove("ABC-9", List.of(scratchRepo), ConfigFile.defaults().projects());
  }

  @Test
  void leavesTheScratchFolderWhereCutFails() throws Exception {
    Path scratch = Files.createDirectories(root.resolve("scratch/ABC-9"));
    Files.writeString(scratch.resolve("plan.md"), "## Repositories\n- [changed] api\n");
    when(world.worktrees().place(any(), any(), any()))
        .thenThrow(new IllegalStateException("git failed"));
    world
        .state()
        .putTask(
            "ABC-9",
            TaskStateBuilder.of(null, null, TaskStatus.PLAN_PENDING)
                .repos(List.of(TaskRepo.of(null, scratch.toString())))
                .build());

    assertThatThrownBy(() -> world.placement().place("ABC-9"))
        .isInstanceOf(IllegalStateException.class);

    verify(world.retired(), never()).remove(any(), any(), any());
    assertThat(world.state().task("ABC-9").orElseThrow().placement().unplaced()).isTrue();
  }
}
