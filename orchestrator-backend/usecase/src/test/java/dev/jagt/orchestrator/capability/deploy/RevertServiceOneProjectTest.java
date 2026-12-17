package dev.jagt.orchestrator.capability.deploy;

import static dev.jagt.orchestrator.capability.deploy.TestDeployProjectsBuilder.deployProjects;
import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.service.git.RevertConflictException;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

class RevertServiceOneProjectTest {

  @TempDir private Path root;
  private RevertWorldModel world;

  @BeforeEach
  void everyProjectDeploysOntoDev() {
    world = RevertWorldModel.of(root);
  }

  @Nested
  class OneProjectLanded {

    @BeforeEach
    void theMergeWasRecorded() {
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
                                          .withMerge("cafebabe1234")))
                              .build()))
                  .build());
    }

    @Test
    void revertsTheDeployedMergeAndReportsTheUndoAsDone() {
      Mockito.when(
              world
                  .gitRevert()
                  .revertMergeAndPush(
                      ArgumentMatchers.any(),
                      ArgumentMatchers.eq("ABC-1"),
                      ArgumentMatchers.eq("dev"),
                      ArgumentMatchers.eq("cafebabe1234"),
                      ArgumentMatchers.anyList()))
          .thenReturn("f00dfeed5678");

      Outcome outcome = world.service().revert("a1");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
      Assertions.assertThat(outcome.message()).contains("f00dfeed");
      Assertions.assertThat(outcome.stamp()).isEqualTo("reverted on dev (f00dfeed)");
    }

    @Test
    void revertsOnTheBranchTheMergeLandedOnWhenTheConfigurationMovedSince() {
      world.deployingWith(deployProjects().withProjDeployBranch("staging").build());
      Mockito.when(
              world
                  .gitRevert()
                  .revertMergeAndPush(
                      ArgumentMatchers.any(),
                      ArgumentMatchers.eq("ABC-1"),
                      ArgumentMatchers.eq("dev"),
                      ArgumentMatchers.eq("cafebabe1234"),
                      ArgumentMatchers.anyList()))
          .thenReturn("f00dfeed5678");

      world.service().revert("a1");

      Mockito.verify(world.gitRevert())
          .revertMergeAndPush(
              ArgumentMatchers.any(),
              ArgumentMatchers.eq("ABC-1"),
              ArgumentMatchers.eq("dev"),
              ArgumentMatchers.eq("cafebabe1234"),
              ArgumentMatchers.anyList());
      Mockito.verify(world.gitRevert(), Mockito.never())
          .revertMergeAndPush(
              ArgumentMatchers.any(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.eq("staging"),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyList());
    }

    @Test
    void refusesToUndoDeployOntoBranchThatIsTheBaseBranch() {
      world.deployingWith(deployProjects().withProjDeployBranch("main").build());

      Assertions.assertThatThrownBy(() -> world.service().revert("a1"))
          .hasMessageContaining("deployBranch equals the base branch");
      Mockito.verify(world.gitRevert(), Mockito.never())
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
              world
                  .gitRevert()
                  .revertMergeAndPush(
                      ArgumentMatchers.any(),
                      ArgumentMatchers.eq("ABC-1"),
                      ArgumentMatchers.eq("dev"),
                      ArgumentMatchers.eq("cafebabe1234"),
                      ArgumentMatchers.anyList()))
          .thenThrow(
              new RevertConflictException(
                  "cafebabe1234", "dev", "details", Path.of("/ABC-1-revert")));

      Outcome outcome = world.service().revert("a1");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.CONFLICT);
      Assertions.assertThat(outcome.message()).contains("/ABC-1-revert", "dev");
      Deployment.Target stopped =
          Objects.requireNonNull(world.state().task("ABC-1").orElseThrow().work().deployment())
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
      world.state().putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.DEPLOYED).build());
    }

    @Test
    void refusesToGuessTheMergeCommitOfDeployItDidNotRecord() {
      Assertions.assertThatThrownBy(() -> world.service().revert("a1"))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("`revert ABC-1 <sha>` takes the one you pick out")
          .hasMessageContaining("proj: on dev no merge names the task")
          .hasMessageNotContaining("by hand");
      Mockito.verify(world.gitRevert(), Mockito.never())
          .revertMergeAndPush(
              ArgumentMatchers.any(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyString(),
              ArgumentMatchers.anyList());
      Assertions.assertThat(world.state().task("ABC-1").orElseThrow().standing().status())
          .isEqualTo(TaskStatus.DEPLOYED);
    }

    @Test
    void listsTheCandidateMergesNewestFirstWhenNoMergeWasRecorded() {
      Mockito.when(world.facts().mergeCandidates(Path.of("/repo"), "dev", "ABC-1"))
          .thenReturn(
              List.of(
                  new GitCaseFacts.Candidate("bbbbbbbb2222", "2026-11-02", "Merge ABC-1 again"),
                  new GitCaseFacts.Candidate("aaaaaaaa1111", "2026-11-01", "Merge ABC-1")));

      Assertions.assertThatThrownBy(() -> world.service().revert("a1"))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining(
              "bbbbbbbb 2026-11-02 Merge ABC-1 again; aaaaaaaa 2026-11-01 Merge ABC-1");
    }

    @Test
    void revertsThePickedMergeWithItsFullShaWhenNoMergeWasRecorded() {
      Mockito.when(world.facts().mergeCandidates(Path.of("/repo"), "dev", "ABC-1"))
          .thenReturn(List.of(world.listed()));

      Outcome outcome = world.service().revertPicked("a1", "aaaaaaa");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.OK);
    }

    @Test
    void refusesPickThatIsNoneOfTheCandidates() {
      Assertions.assertThatThrownBy(() -> world.service().revertPicked("a1", "deadbeef"))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("`deadbeef` is none of the candidates");
      Mockito.verify(world.gitRevert(), Mockito.never())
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
      world
          .state()
          .putTask(
              "ABC-1",
              TestDeployTaskBuilder.apiAndWebTask().withStatus(TaskStatus.DEPLOYED).build());
      world.deployingWith(deployProjects().withWebDeployBranch("staging").build());
    }

    @Test
    void leavesTheOtherRepositoryLiveWhenThePickedMergeIsOneOfSeveral() {
      Mockito.when(world.facts().mergeCandidates(Path.of("/repo/api"), "dev", "ABC-1"))
          .thenReturn(List.of(world.listed()));

      Outcome outcome = world.service().revertPicked("a1", "aaaaaaa");

      Assertions.assertThat(outcome.kind()).isEqualTo(Outcome.Kind.PARTIAL);
      Assertions.assertThat(outcome.message()).contains("api").contains("still live");
    }

    @Test
    void listsCandidatesOfEveryRepositoryWhenNoMergeCommitWasEverRecorded() {
      Assertions.assertThatThrownBy(() -> world.service().revert("a1"))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("api: on dev no merge names the task")
          .hasMessageContaining("web: on staging no merge names the task");
    }
  }
}
