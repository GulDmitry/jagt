package dev.jagt.orchestrator.job.checker.workspace;

import static dev.jagt.orchestrator.job.checker.workspace.WorkspaceWorldModel.BRANCH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.git.GitRepos;
import dev.jagt.orchestrator.service.git.GitScenariosModel;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorkspaceRequestsBranchTest {

  @TempDir private Path dir;
  private WorkspaceWorldModel world;

  @BeforeEach
  void cloneWithItsWorkspace() throws IOException {
    world = new WorkspaceWorldModel(dir);
  }

  @Test
  void branchMergedIntoTheBaseRestartsFromTheBaseAndCarriesNoOneElsesFiles() throws Exception {
    world.propose("ABC-42");
    Path other =
        GitScenariosModel.siblingClone(
            world.runner(), dir, GitRepos.originOf(dir, "repo"), "other");
    GitRepos.git(
        world.runner(), other, "merge", "-q", "--no-ff", "-m", "merge", "origin/" + BRANCH);
    Files.writeString(other.resolve("other.txt"), "another change");
    GitRepos.git(world.runner(), other, "add", "other.txt");
    GitRepos.git(world.runner(), other, "commit", "-qm", "other");
    GitRepos.git(world.runner(), other, "push", "-q", "origin", "main");
    Files.writeString(world.workspace().resolve("flows/login.md"), "login flow, changed");

    world.propose("ABC-43");

    world.git("fetch", "-q");
    assertThat(world.git("diff", "--name-only", "origin/main", "origin/" + BRANCH).stdout().trim())
        .isEqualTo("workspace/flows/login.md");
  }

  @Test
  void humansLocalBranchOfTheSameNameWithUnpushedCommitSurvivesCheck() throws Exception {
    Path human = dir.resolve("human");
    GitRepos.addWorktree(world.runner(), world.repo(), human, BRANCH);
    Files.writeString(human.resolve("mine.txt"), "unpushed");
    GitRepos.commit(world.runner(), human, "mine");
    world.git("worktree", "remove", "--force", human.toString());
    final String before = world.git("rev-parse", BRANCH).stdout();

    world.propose("ABC-42");

    assertThat(world.git("rev-parse", BRANCH).stdout()).isEqualTo(before);
    assertThat(world.branchFiles()).contains("workspace/flows/login.md");
  }

  @Test
  void humansWorktreeHoldingTheBranchOfTheSameNameDoesNotBlockCheck() {
    GitRepos.addWorktree(world.runner(), world.repo(), dir.resolve("human"), BRANCH);

    world.propose("ABC-42");

    assertThat(world.branchFiles()).contains("workspace/flows/login.md");
  }

  @Test
  void branchSquashMergedAndLeftStandingRestartsFromTheBaseWhereNoRequestIsOpen() throws Exception {
    world.propose("ABC-42");
    Path other =
        GitScenariosModel.siblingClone(
            world.runner(), dir, GitRepos.originOf(dir, "repo"), "other");
    GitRepos.git(world.runner(), other, "merge", "-q", "--squash", "origin/" + BRANCH);
    GitRepos.git(world.runner(), other, "commit", "-qm", "squashed");
    GitRepos.git(world.runner(), other, "push", "-q", "origin", "main");
    Files.writeString(world.workspace().resolve("flows/login.md"), "login flow, changed");
    when(world.host().openRequestOf(eq("repo"), any(), eq(BRANCH)))
        .thenReturn(new Answer<>(Optional.of(""), TokenUsage.NONE));

    world.propose("ABC-43");

    world.git("fetch", "-q");
    assertThat(world.git("rev-list", "--count", "origin/main..origin/" + BRANCH).stdout().trim())
        .isEqualTo("1");
  }

  @Test
  void checkoutLeftByCrashedRunIsReplaced() throws Exception {
    Path stale =
        Files.createDirectories(dir.resolve("data/role-branches/repo-" + BRANCH.replace('/', '-')));
    Files.writeString(stale.resolve("stale.txt"), "left behind");

    world.propose("ABC-42");

    assertThat(world.branchFiles()).contains("workspace/flows/login.md");
  }

  @Test
  void localCommitOfTheHumansCheckoutIsNotCarriedOntoTheBranch() throws Exception {
    Files.writeString(world.repo().resolve("local.txt"), "unpushed");
    world.git("add", "local.txt");
    world.git("commit", "-qm", "local");
    when(world.host().openRequestOf(eq("repo"), any(), eq(BRANCH)))
        .thenReturn(new Answer<>(Optional.of(""), TokenUsage.NONE));

    world.propose("ABC-42");

    world.git("fetch", "-q");
    assertThat(world.git("diff", "--name-only", "origin/main", "origin/" + BRANCH).stdout().trim())
        .isEqualTo("workspace/flows/login.md");
  }

  @Test
  void requestLookupThatThrowsIsReportedAsItsJobsFailure() {
    when(world.host().openRequestOf(eq("repo"), any(), eq(BRANCH)))
        .thenThrow(new PortFailure("host down"));

    world.propose("ABC-42");

    assertThat(world.faults().causes()).containsExactly("host down");
  }

  @Test
  void requestLookupThatFailsPushesNothing() {
    when(world.host().openRequestOf(eq("repo"), any(), eq(BRANCH)))
        .thenReturn(Answer.failed(TokenUsage.NONE, "glab exited 1"));

    world.propose("ABC-42");

    assertThat(world.git("ls-remote", "origin", BRANCH).stdout()).isBlank();
    verify(world.host(), never()).openRequest(eq("repo"), any(), any());
    assertThat(world.faults().causes()).containsExactly("glab exited 1");
  }
}
