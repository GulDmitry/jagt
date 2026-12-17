package dev.jagt.orchestrator.job.checker.workspace;

import static dev.jagt.orchestrator.job.checker.workspace.WorkspaceWorldModel.BRANCH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.service.git.GitRepos;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorkspaceRequestsTest {

  @TempDir private Path dir;
  private WorkspaceWorldModel world;

  @BeforeEach
  void cloneWithItsWorkspace() throws IOException {
    world = new WorkspaceWorldModel(dir);
  }

  @Test
  void oneRequestCarriesNewFlowAndTheBaseBranchIsUntouched() {
    final String baseBefore = world.git("rev-parse", "origin/main").stdout();

    world.propose("ABC-42");

    assertThat(world.branchFiles()).contains("workspace/flows/login.md");
    assertThat(world.git("rev-parse", "origin/main").stdout()).isEqualTo(baseBefore);
    verify(world.host())
        .openRequest(
            eq("repo"),
            any(),
            eq(
                new RequestDraft(
                    BRANCH,
                    "main",
                    "Acceptance acceptance workspace after ABC-42",
                    "Written by the acceptance role of jagt. Review before merging.")));
  }

  @Test
  void noCheckoutAndNoLocalBranchRemainAfterwards() {
    world.propose("ABC-42");

    assertThat(dir.resolve("data/role-branches/repo-" + BRANCH.replace('/', '-'))).doesNotExist();
    assertThat(world.git("branch", "--list", BRANCH).stdout()).isBlank();
  }

  @Test
  void laterCheckAddsOneCommitToTheSameBranch() throws Exception {
    world.propose("ABC-42");
    Files.writeString(world.workspace().resolve("flows/login.md"), "login flow, changed");

    world.propose("ABC-43");

    world.git("fetch", "-q");
    assertThat(world.git("rev-list", "--count", "origin/main..origin/" + BRANCH).stdout().trim())
        .isEqualTo("2");
    verify(world.host(), times(2)).openRequest(eq("repo"), any(), any());
  }

  @Test
  void checkThatChangedNothingAddsNoCommit() {
    world.propose("ABC-42");

    world.propose("ABC-43");

    world.git("fetch", "-q");
    assertThat(world.git("rev-list", "--count", "origin/main..origin/" + BRANCH).stdout().trim())
        .isEqualTo("1");
  }

  @Test
  void workspaceEqualToTheBaseBranchPushesAndOpensNothing() throws Exception {
    GitRepos.commit(world.runner(), world.repo(), "workspace");
    world.git("push", "-q", "origin", "main");

    world.propose("ABC-42");

    assertThat(world.git("ls-remote", "origin", BRANCH).stdout()).isBlank();
    verify(world.host(), never()).openRequest(eq("repo"), any(), any());
  }

  @Test
  void gitignoredFileIsNeverCommitted() throws Exception {
    Files.writeString(world.workspace().resolve(".gitignore"), ".env\n");
    Files.writeString(world.workspace().resolve(".env"), "LOGIN=secret");

    world.propose("ABC-42");

    assertThat(world.branchFiles()).contains("workspace/.gitignore").doesNotContain(".env\n");
  }

  @Test
  void symbolicLinkToFileOutsideTheRepositoryIsNeverCommitted() throws Exception {
    Path outside = Files.writeString(dir.resolve("outside.txt"), "not for the repository");
    Files.createSymbolicLink(world.workspace().resolve("flows/outside.md"), outside);

    world.propose("ABC-42");

    assertThat(world.branchFiles())
        .contains("workspace/flows/login.md")
        .doesNotContain("outside.md");
  }

  @Test
  void deletedFlowLeavesTheBranchToo() throws Exception {
    world.propose("ABC-42");
    Files.writeString(world.workspace().resolve("flows/logout.md"), "logout flow");
    world.propose("ABC-43");
    Files.delete(world.workspace().resolve("flows/login.md"));

    world.propose("ABC-44");

    assertThat(world.branchFiles())
        .contains("workspace/flows/logout.md")
        .doesNotContain("workspace/flows/login.md");
  }

  @Test
  void trackedFileDeletedFromTheWorkspaceLeavesTheBranchToo() throws Exception {
    Files.writeString(world.workspace().resolve("flows/logout.md"), "logout flow");
    GitRepos.commit(world.runner(), world.repo(), "workspace");
    world.git("push", "-q", "origin", "main");
    Files.delete(world.workspace().resolve("flows/login.md"));
    Files.writeString(world.workspace().resolve("flows/logout.md"), "logout flow, changed");

    world.propose("ABC-42");

    assertThat(world.branchFiles())
        .contains("workspace/flows/logout.md")
        .doesNotContain("workspace/flows/login.md");
  }
}
