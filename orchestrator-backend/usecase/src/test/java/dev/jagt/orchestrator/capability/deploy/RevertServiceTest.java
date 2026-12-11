package dev.jagt.orchestrator.capability.deploy;

import static dev.jagt.orchestrator.capability.deploy.TestDeployProjectsBuilder.deployProjects;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.deploy.DeployTargets;
import dev.jagt.orchestrator.service.git.DeployLeftovers;
import dev.jagt.orchestrator.service.git.GitRevert;
import dev.jagt.orchestrator.service.git.RevertState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

class RevertServiceTest {

  @TempDir private Path root;
  private final ConfigService config = Mockito.mock(ConfigService.class);
  private final DeployLeftovers deployLeftovers = Mockito.mock(DeployLeftovers.class);
  private final GitRevert gitRevert = Mockito.mock(GitRevert.class);
  private final RevertState revertState = Mockito.mock(RevertState.class);
  private final ConfigFile projects = deployProjects().build();
  private final GitCaseFacts facts = Mockito.mock(GitCaseFacts.class);
  private final GitCaseFacts.Candidate listed =
      new GitCaseFacts.Candidate("aaaaaaaa1111", "2026-11-01", "Merge ABC-1");
  private StateService state;
  private RevertService service;

  @BeforeEach
  void everyProjectDeploysOntoDev() {
    state = stateService().withRoot(root).build();
    Mockito.doAnswer(_ -> projects).when(config).load();
    Mockito.doAnswer(call -> projects.projects().get(call.getArgument(0, String.class)))
        .when(config)
        .project(ArgumentMatchers.anyString());
    service =
        new RevertService(
            state,
            new DeployTargets(config),
            new RevertRunner(state, deployLeftovers, gitRevert, new FakeClock()),
            revertState,
            facts);
    Mockito.when(facts.picked(List.of(listed), "aaaaaaa")).thenReturn(Optional.of(listed));
    Mockito.when(
            gitRevert.revertMergeAndPush(
                ArgumentMatchers.any(),
                ArgumentMatchers.eq("ABC-1"),
                ArgumentMatchers.eq("dev"),
                ArgumentMatchers.eq("aaaaaaaa1111"),
                ArgumentMatchers.anyList()))
        .thenReturn("rev1234567");
  }

  @Test
  void refusesTaskThatIsNotThereNamingIt() {
    Assertions.assertThatThrownBy(() -> service.revert("ABC-9"))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("No task ABC-9")
        .extracting("code")
        .isEqualTo(Refusal.Code.NO_SUCH_TASK);
  }

  @Test
  void revertsTheFixesOfDeployWithItsMergeNewestFirst() {
    state.putTask(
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
            gitRevert.revertMergeAndPush(
                ArgumentMatchers.any(),
                ArgumentMatchers.eq("ABC-1"),
                ArgumentMatchers.eq("dev"),
                ArgumentMatchers.eq("cafebabe1234"),
                ArgumentMatchers.eq(List.of("f1x2", "f1x1"))))
        .thenReturn("f00dfeed5678");

    Outcome outcome = service.revert("a1");

    Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
    Assertions.assertThat(
            Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().deployment()).live())
        .isFalse();
    Mockito.verify(gitRevert)
        .revertMergeAndPush(
            ArgumentMatchers.any(),
            ArgumentMatchers.eq("ABC-1"),
            ArgumentMatchers.eq("dev"),
            ArgumentMatchers.eq("cafebabe1234"),
            ArgumentMatchers.eq(List.of("f1x2", "f1x1")));
  }

  @Test
  void listsEveryRepositoryEvenOneWhoseProjectLeftTheConfiguration() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of(null, null, TaskStatus.DEPLOYED)
            .repos(List.of(TaskRepo.of("api", "/api-wt"), TaskRepo.of("gone", "/gone-wt")))
            .ticket(tb -> tb.alias("a1"))
            .build());

    Assertions.assertThatThrownBy(() -> service.revert("a1"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("api: on dev no merge names the task")
        .hasMessageContaining("gone: no deploy branch is configured");
  }

  @Test
  void revertsWhatLandedWhenRepositoryThatNeverLandedHasLeftTheConfiguration() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of(null, null, TaskStatus.DEPLOY_CONFLICT)
            .repos(List.of(TaskRepo.of("api", "/api-wt"), TaskRepo.of("gone", "/gone-wt")))
            .ticket(tb -> tb.alias("a1"))
            .build());
    state.updateTask(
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
    Mockito.when(config.project("gone"))
        .thenThrow(new IllegalArgumentException("Unknown project 'gone'"));
    Mockito.when(
            gitRevert.revertMergeAndPush(
                Path.of("/repo/api"), "ABC-1", "dev", "cafebabe1234", List.of()))
        .thenReturn("beef00991122");

    Outcome outcome = service.revert("a1");

    Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
  }
}
