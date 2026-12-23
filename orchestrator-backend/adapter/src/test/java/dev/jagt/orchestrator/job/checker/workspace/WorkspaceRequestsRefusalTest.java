package dev.jagt.orchestrator.job.checker.workspace;

import static dev.jagt.orchestrator.job.checker.workspace.WorkspaceWorldModel.BRANCH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.git.GitScenariosModel;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorkspaceRequestsRefusalTest {

  @TempDir private Path dir;
  private WorkspaceWorldModel world;

  @BeforeEach
  void cloneWithItsWorkspace() throws IOException {
    world = new WorkspaceWorldModel(dir);
  }

  @Test
  void folderOutsideEveryProjectIsLeftAlone() throws Exception {
    Path outside = Files.createDirectories(dir.resolve("elsewhere"));

    world.propose(outside, "ABC-42");

    verifyNoInteractions(world.host());
    assertThat(world.git("ls-remote", "origin", BRANCH).stdout()).isBlank();
  }

  @Test
  void projectsOwnRootIsNotWorkspaceInsideIt() {
    world.propose(world.repo(), "ABC-42");

    verifyNoInteractions(world.host());
  }

  @Test
  void projectKeptOnThisMachineGetsNothing() {
    when(world.config().load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "repo",
                        new ProjectConfig(
                            new ProjectConfig.Repository(
                                world.repo().toString(),
                                List.of(),
                                null,
                                List.of(),
                                List.of(),
                                null,
                                null,
                                null),
                            new ProjectConfig.Branches("main", null, "none", Map.of()),
                            ProjectConfig.CodeHost.defaults(),
                            new ProjectConfig.Verify(List.of(), null, List.of()),
                            ProjectConfig.Setup.NONE))));

    world.propose("ABC-42");

    verifyNoInteractions(world.host());
    assertThat(world.git("ls-remote", "origin", BRANCH).stdout()).isBlank();
  }

  @Test
  void branchNamedLikeTheBaseBranchIsRefused() {
    when(world.config().load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "repo",
                        new ProjectConfig(
                            world.repo().toString(), "origin/" + BRANCH, null, List.of()))));

    world.propose("ABC-42");

    verify(world.host(), never()).openRequest(eq("repo"), any(), any());
    assertThat(world.git("ls-remote", "origin", BRANCH).stdout()).isBlank();
  }

  @Test
  void branchNamedLikeTheDeployBranchIsRefused() {
    when(world.config().load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "repo",
                        new ProjectConfig(
                            world.repo().toString(), "origin/main", BRANCH, List.of()))));

    world.propose("ABC-42");

    verify(world.host(), never()).openRequest(eq("repo"), any(), any());
    assertThat(world.git("ls-remote", "origin", BRANCH).stdout()).isBlank();
  }

  @Test
  void hostThatRefusesTheRequestLeavesTheBranchPushedForTheNextCheck() {
    when(world.host().openRequest(eq("repo"), any(), any()))
        .thenReturn(Answer.failed(TokenUsage.NONE, "glab exited 1"));

    world.propose("ABC-42");

    assertThat(world.branchFiles()).contains("workspace/flows/login.md");
  }

  @Test
  void hostThatOpensNoRequestStillGetsTheBranch() {
    when(world.host().openRequest(eq("repo"), any(), any())).thenReturn(Answer.unavailable());

    world.propose("ABC-42");

    assertThat(world.branchFiles()).contains("workspace/flows/login.md");
  }

  @Test
  void pushThatFailsOpensNoRequest() {
    GitScenariosModel.refusePushes(world.runner(), world.repo(), dir);

    world.propose("ABC-42");

    verify(world.host(), never()).openRequest(eq("repo"), any(), any());
  }

  @Test
  void projectWhosePathIsGoneDoesNotHideTheOneHoldingTheFolder() {
    when(world.config().load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    new TreeMap<>(
                        Map.of(
                            "gone",
                            new ProjectConfig(
                                dir.resolve("missing").toString(), "origin/main", null, List.of()),
                            "repo",
                            new ProjectConfig(
                                world.repo().toString(), "origin/main", null, List.of())))));

    world.propose("ABC-42");

    verify(world.host()).openRequest(eq("repo"), any(), any());
  }
}
