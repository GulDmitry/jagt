package dev.jagt.orchestrator.capability.deploy;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

class RevertServiceTest {

  @TempDir private Path root;
  private RevertWorldModel world;

  @BeforeEach
  void everyProjectDeploysOntoDev() {
    world = RevertWorldModel.of(root);
  }

  @Test
  void refusesTaskThatIsNotThereNamingIt() {
    Assertions.assertThatThrownBy(() -> world.service().revert("ABC-9"))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("No task ABC-9")
        .extracting("code")
        .isEqualTo(Refusal.Code.NO_SUCH_TASK);
  }

  @Test
  void revertsTheFixesOfDeployWithItsMergeNewestFirst() {
    world
        .state()
        .putTask(
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
                .ticket(tb -> tb.alias("a1"))
                .work(wb ->
                    wb.deployment(
                        TestDeploymentBuilder.deployment()
                            .withTargets(
                                List.of(
                                    Deployment.Target.of("proj", "dev")
                                        .withMerge("cafebabe1234")
                                        .withFix("f1x1")
                                        .withFix("f1x2")))
                            .build()))
                .build());
    Mockito.when(
            world
                .gitRevert()
                .revertMergeAndPush(
                    ArgumentMatchers.any(),
                    ArgumentMatchers.eq("ABC-1"),
                    ArgumentMatchers.eq("dev"),
                    ArgumentMatchers.eq("cafebabe1234"),
                    ArgumentMatchers.eq(List.of("f1x2", "f1x1"))))
        .thenReturn("f00dfeed5678");

    Outcome outcome = world.service().revert("a1");

    Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
    Assertions.assertThat(
            Objects.requireNonNull(world.state().task("ABC-1").orElseThrow().work().deployment())
                .live())
        .isFalse();
    Mockito.verify(world.gitRevert())
        .revertMergeAndPush(
            ArgumentMatchers.any(),
            ArgumentMatchers.eq("ABC-1"),
            ArgumentMatchers.eq("dev"),
            ArgumentMatchers.eq("cafebabe1234"),
            ArgumentMatchers.eq(List.of("f1x2", "f1x1")));
  }

  @Test
  void listsEveryRepositoryEvenOneWhoseProjectLeftTheConfiguration() {
    world
        .state()
        .putTask(
            "ABC-1",
            TaskStateBuilder.of(null, null, TaskStatus.DEPLOYED)
                .repos(List.of(TaskRepo.of("api", "/api-wt"), TaskRepo.of("gone", "/gone-wt")))
                .ticket(tb -> tb.alias("a1"))
                .build());

    Assertions.assertThatThrownBy(() -> world.service().revert("a1"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("api: on dev no merge names the task")
        .hasMessageContaining("gone: no deploy branch is configured");
  }

  @Test
  void revertsWhatLandedWhenRepositoryThatNeverLandedHasLeftTheConfiguration() {
    world
        .state()
        .putTask(
            "ABC-1",
            TaskStateBuilder.of(null, null, TaskStatus.DEPLOY_CONFLICT)
                .repos(List.of(TaskRepo.of("api", "/api-wt"), TaskRepo.of("gone", "/gone-wt")))
                .ticket(tb -> tb.alias("a1"))
                .build());
    world
        .state()
        .updateTask(
            "ABC-1",
            t ->
                t.withWork(w ->
                    w.withDeployment(
                        TestDeploymentBuilder.deployment()
                            .withTargets(
                                List.of(
                                    Deployment.Target.of("api", "dev").withMerge("cafebabe1234"),
                                    Deployment.Target.of("gone", "dev")))
                            .build())));
    Mockito.when(world.config().project("gone"))
        .thenThrow(new IllegalArgumentException("Unknown project 'gone'"));
    Mockito.when(
            world
                .gitRevert()
                .revertMergeAndPush(
                    Path.of("/repo/api"), "ABC-1", "dev", "cafebabe1234", List.of()))
        .thenReturn("beef00991122");

    Outcome outcome = world.service().revert("a1");

    Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
  }
}
