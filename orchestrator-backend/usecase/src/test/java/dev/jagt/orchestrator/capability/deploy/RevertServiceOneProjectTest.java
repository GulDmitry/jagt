package dev.jagt.orchestrator.capability.deploy;

import static dev.jagt.orchestrator.capability.deploy.TestDeployProjectsBuilder.deployProjects;
import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.deploy.DeployTargets;
import dev.jagt.orchestrator.service.git.DeployLeftovers;
import dev.jagt.orchestrator.service.git.GitRevert;
import dev.jagt.orchestrator.service.git.RevertConflictException;
import dev.jagt.orchestrator.service.git.RevertState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

class RevertServiceOneProjectTest {

  @TempDir private Path root;
  private final ConfigService config = Mockito.mock(ConfigService.class);
  private final DeployLeftovers deployLeftovers = Mockito.mock(DeployLeftovers.class);
  private final GitRevert gitRevert = Mockito.mock(GitRevert.class);
  private final RevertState revertState = Mockito.mock(RevertState.class);
  private ConfigFile projects = deployProjects().build();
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

  @Nested
  class OneProjectLanded {

    @BeforeEach
    void theMergeWasRecorded() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
              .ticket(tb -> tb.alias("a1"))
              .work(wb ->
                  wb.deployment(
                      TestDeploymentBuilder.deployment()
                          .withTargets(
                              List.of(
                                  Deployment.Target.of("proj", "dev").withMerge("cafebabe1234")))
                          .build()))
              .build());
    }

    @Test
    void revertsTheDeployedMergeAndReportsTheUndoAsDone() {
      Mockito.when(
              gitRevert.revertMergeAndPush(
                  ArgumentMatchers.any(),
                  ArgumentMatchers.eq("ABC-1"),
                  ArgumentMatchers.eq("dev"),
                  ArgumentMatchers.eq("cafebabe1234"),
                  ArgumentMatchers.anyList()))
          .thenReturn("f00dfeed5678");

      Outcome outcome = service.revert("a1");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
      Assertions.assertThat(outcome.message()).contains("f00dfeed");
      Assertions.assertThat(outcome.stamp()).isEqualTo("reverted on dev (f00dfeed)");
    }

    @Test
    void revertsOnTheBranchTheMergeLandedOnWhenTheConfigurationMovedSince() {
      projects = deployProjects().withProjDeployBranch("staging").build();
      Mockito.when(
              gitRevert.revertMergeAndPush(
                  ArgumentMatchers.any(),
                  ArgumentMatchers.eq("ABC-1"),
                  ArgumentMatchers.eq("dev"),
                  ArgumentMatchers.eq("cafebabe1234"),
                  ArgumentMatchers.anyList()))
          .thenReturn("f00dfeed5678");

      service.revert("a1");

      Mockito.verify(gitRevert)
          .revertMergeAndPush(
              ArgumentMatchers.any(),
              ArgumentMatchers.eq("ABC-1"),
              ArgumentMatchers.eq("dev"),
              ArgumentMatchers.eq("cafebabe1234"),
              ArgumentMatchers.anyList());
      Mockito.verify(gitRevert, Mockito.never())
          .revertMergeAndPush(
              ArgumentMatchers.any(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.eq("staging"),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyList());
    }

    @Test
    void refusesToUndoDeployOntoBranchThatIsTheBaseBranch() {
      projects = deployProjects().withProjDeployBranch("main").build();

      Assertions.assertThatThrownBy(() -> service.revert("a1"))
          .hasMessageContaining("deployBranch equals the base branch");
      Mockito.verify(gitRevert, Mockito.never())
          .revertMergeAndPush(
              ArgumentMatchers.any(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyList());
    }

    @Test
    void handsConflictingRevertBackAsConflictNamingItsWorktreeAndPushesNothing() {
      Mockito.when(
              gitRevert.revertMergeAndPush(
                  ArgumentMatchers.any(),
                  ArgumentMatchers.eq("ABC-1"),
                  ArgumentMatchers.eq("dev"),
                  ArgumentMatchers.eq("cafebabe1234"),
                  ArgumentMatchers.anyList()))
          .thenThrow(
              new RevertConflictException(
                  "cafebabe1234", "dev", "details", Path.of("/ABC-1-revert")));

      Outcome outcome = service.revert("a1");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.CONFLICT);
      Assertions.assertThat(outcome.message()).contains("/ABC-1-revert", "dev");
      Deployment.Target stopped =
          Objects.requireNonNull(state.task("ABC-1").orElseThrow().work().deployment())
              .conflictedTarget()
              .orElseThrow();
      Assertions.assertThat(Objects.requireNonNull(stopped.progress().conflict()).cause())
          .isEqualTo(Deployment.Cause.REVERT);
      Assertions.assertThat(stopped.landed()).isTrue();
    }
  }

  @Nested
  class OneProjectWithoutRecordedMerge {

    @BeforeEach
    void theDeployRecordedNoMerge() {
      state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.DEPLOYED).build());
    }

    @Test
    void refusesToGuessTheMergeCommitOfDeployItDidNotRecord() {
      Assertions.assertThatThrownBy(() -> service.revert("a1"))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("`revert ABC-1 <sha>` takes the one you pick out")
          .hasMessageContaining("proj: on dev no merge names the task")
          .hasMessageNotContaining("by hand");
      Mockito.verify(gitRevert, Mockito.never())
          .revertMergeAndPush(
              ArgumentMatchers.any(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyList());
      Assertions.assertThat(state.task("ABC-1").orElseThrow().standing().status())
          .isEqualTo(TaskStatus.DEPLOYED);
    }

    @Test
    void listsTheCandidateMergesNewestFirstWhenNoMergeWasRecorded() {
      Mockito.when(facts.mergeCandidates(Path.of("/repo"), "dev", "ABC-1"))
          .thenReturn(
              List.of(
                  new GitCaseFacts.Candidate("bbbbbbbb2222", "2026-11-02", "Merge ABC-1 again"),
                  new GitCaseFacts.Candidate("aaaaaaaa1111", "2026-11-01", "Merge ABC-1")));

      Assertions.assertThatThrownBy(() -> service.revert("a1"))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining(
              "bbbbbbbb 2026-11-02 Merge ABC-1 again; aaaaaaaa 2026-11-01 Merge ABC-1");
    }

    @Test
    void revertsThePickedMergeWithItsFullShaWhenNoMergeWasRecorded() {
      Mockito.when(facts.mergeCandidates(Path.of("/repo"), "dev", "ABC-1"))
          .thenReturn(List.of(listed));

      Outcome outcome = service.revertPicked("a1", "aaaaaaa");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
    }

    @Test
    void refusesPickThatIsNoneOfTheCandidates() {
      Assertions.assertThatThrownBy(() -> service.revertPicked("a1", "deadbeef"))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("`deadbeef` is none of the candidates");
      Mockito.verify(gitRevert, Mockito.never())
          .revertMergeAndPush(
              ArgumentMatchers.any(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyList());
    }
  }

  @Nested
  class ApiAndWebWithoutRecordedMerge {

    @BeforeEach
    void webDeploysOntoStaging() {
      state.putTask(
          "ABC-1", TestDeployTaskBuilder.apiAndWebTask().withStatus(TaskStatus.DEPLOYED).build());
      projects = deployProjects().withWebDeployBranch("staging").build();
    }

    @Test
    void leavesTheOtherRepositoryLiveWhenThePickedMergeIsOneOfSeveral() {
      Mockito.when(facts.mergeCandidates(Path.of("/repo/api"), "dev", "ABC-1"))
          .thenReturn(List.of(listed));

      Outcome outcome = service.revertPicked("a1", "aaaaaaa");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.PARTIAL);
      Assertions.assertThat(outcome.message()).contains("api").contains("still live");
    }

    @Test
    void listsCandidatesOfEveryRepositoryWhenNoMergeCommitWasEverRecorded() {
      Assertions.assertThatThrownBy(() -> service.revert("a1"))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("api: on dev no merge names the task")
          .hasMessageContaining("web: on staging no merge names the task");
    }
  }
}
