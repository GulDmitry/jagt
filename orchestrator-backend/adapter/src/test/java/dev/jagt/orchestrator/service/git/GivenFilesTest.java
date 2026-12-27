package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GivenFilesTest {

  private static final String BRANCH = "jagt/refine-a-class";

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final GitCommands commands = GitServicesModel.commands(runner);
  private final RepositoryReads reads = GitServicesModel.reads(commands, runner);
  private Path repo;
  private ProjectConfig project;

  @BeforeEach
  void cloneProject() throws Exception {
    repo = GitRepos.clone(runner, dir, "repo", "base");
    project = new ProjectConfig(repo.toString(), "origin/main", "dev", List.of());
  }

  @Test
  void pushesFilesOnTheBranchAloneAndLeavesBaseAndCheckoutUntouched() {
    boolean pushed =
        reads.publishFiles(
            "p",
            project,
            Map.of("docs/decisions/a-class.md", "# A class\n"),
            BRANCH,
            "Propose a class",
            dir.resolve("cut"));

    assertThat(pushed).isTrue();
    assertThat(GitRepos.git(runner, repo, "ls-remote", "--heads", "origin").stdout())
        .contains("refs/heads/" + BRANCH)
        .contains("refs/heads/main");
    assertThat(
            GitRepos.git(
                    runner,
                    repo,
                    "--git-dir",
                    GitRepos.originOf(dir, "repo").toString(),
                    "show",
                    BRANCH + ":docs/decisions/a-class.md")
                .stdout())
        .isEqualToIgnoringWhitespace("# A class");
    assertThat(repo.resolve("docs")).doesNotExist();
    assertThat(dir.resolve("cut")).doesNotExist();
  }

  @Test
  void pushesNothingWhereTheFilesAreAlreadyTheBases() throws Exception {
    Files.writeString(repo.resolve("f.txt"), "base");

    boolean pushed =
        reads.publishFiles(
            "p", project, Map.of("f.txt", "base"), BRANCH, "Same", dir.resolve("cut"));

    assertThat(pushed).isFalse();
  }

  @Test
  void refusesPathLeavingTheRepository() {
    assertThatThrownBy(() ->
            reads.publishFiles(
                "p", project, Map.of("../x.md", "x"), BRANCH, "Out", dir.resolve("cut")))
        .isInstanceOf(PortFailure.class);
  }

  @Test
  void refusesTheBaseBranch() {
    assertThatThrownBy(() ->
            reads.publishFiles(
                "p", project, Map.of("a.md", "x"), "main", "Base", dir.resolve("cut")))
        .isInstanceOf(PortFailure.class);
  }
}
