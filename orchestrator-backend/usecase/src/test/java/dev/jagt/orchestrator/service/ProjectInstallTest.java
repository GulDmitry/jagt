package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.port.reach.ReachNeed;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.ProjectConfig.Setup.Dependencies;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProjectInstallTest {

  private static final String REFUSED =
      "Could not GET 'https://registry.example/lib.pom'. Received status code 401 from server:"
          + " Unauthorized";

  private final RepositoryReads reads = mock(RepositoryReads.class);
  private final Processes processes = mock(Processes.class);
  private final ReachLedger reach = new ReachLedger();
  private MarkerPaths markers;
  private ProjectInstall install;
  private Path project;
  private NewRepo repo;

  @BeforeEach
  void setUp(@TempDir Path root) throws Exception {
    markers = new MarkerPaths(new Layout(root, null));
    Files.createDirectories(markers.beside("installed-api").getParent());
    install = new ProjectInstall(reads, processes, markers, reach);
    project = Files.createDirectories(root.resolve("repo"));
    Files.createDirectories(project.resolve("node_modules"));
    Files.writeString(project.resolve("node_modules").resolve("lib.js"), "module");
    repo =
        new NewRepo(
            "api",
            TestProjectConfigBuilder.projectConfig()
                .withSetup(
                    new ProjectConfig.Setup(
                        List.of(),
                        null,
                        List.of(),
                        List.of(),
                        null,
                        new Dependencies(List.of("npm", "ci"), List.of("node_modules")),
                        List.of(),
                        null))
                .build(),
            project,
            root.resolve("wt"),
            project.resolve(".git"),
            "origin/main",
            "u",
            true);
    Files.createDirectories(repo.worktreePath());
  }

  @Test
  @Tag("scenario:task-start/a-base-branch-that-gained-commits")
  void runsTheInstallInTheProjectsOwnCheckoutAndClonesItsFoldersWhereNoRunWasRecorded()
      throws Exception {
    when(reads.baseCommit(project, "origin/main")).thenReturn("c1");
    when(processes.run(any(), any(), anyList())).thenReturn(new Processes.Result(0, "", ""));

    install.intoWorktree(repo);

    verify(processes).run(project, Duration.ofMinutes(20), List.of("npm", "ci"));
    assertThat(repo.worktreePath().resolve("node_modules").resolve("lib.js")).hasContent("module");
    assertThat(markers.beside("installed-api")).hasContent("c1");
  }

  @Test
  @Tag("scenario:task-start/a-base-branch-that-has-not-moved")
  void runsNoInstallWhereTheBaseBranchHasNotMovedSinceTheLastGreenRunButClonesTheFolders()
      throws Exception {
    Files.writeString(markers.beside("installed-api"), "c1");
    when(reads.baseCommit(project, "origin/main")).thenReturn("c1");

    install.intoWorktree(repo);

    verifyNoInteractions(processes);
    assertThat(repo.worktreePath().resolve("node_modules").resolve("lib.js")).hasContent("module");
  }

  @Test
  @Tag("scenario:task-start/a-base-branch-that-gained-commits")
  void runsTheInstallAgainWhereTheBaseBranchGainedCommits() throws Exception {
    Files.writeString(markers.beside("installed-api"), "c1");
    when(reads.baseCommit(project, "origin/main")).thenReturn("c2");
    when(processes.run(any(), any(), anyList())).thenReturn(new Processes.Result(0, "", ""));

    install.intoWorktree(repo);

    verify(processes).run(project, Duration.ofMinutes(20), List.of("npm", "ci"));
    assertThat(markers.beside("installed-api")).hasContent("c2");
  }

  @Test
  @Tag("scenario:task-start/a-red-install")
  void failsTheStartNamingProjectAndExitWhereTheInstallFailsForAnotherCause() throws Exception {
    when(reads.baseCommit(project, "origin/main")).thenReturn("c1");
    when(processes.run(any(), any(), anyList()))
        .thenReturn(new Processes.Result(2, "", "disk full"));

    assertThatThrownBy(() -> install.intoWorktree(repo))
        .isInstanceOf(SetupFailed.class)
        .hasMessageContaining("[api]")
        .hasMessageContaining("exited 2")
        .hasMessageContaining("disk full");
    assertThat(markers.beside("installed-api")).doesNotExist();
  }

  @Test
  @Tag("scenario:task-start/a-red-install")
  void failsTheStartNamingProjectWhereTheInstallPassesItsLimit() {
    when(reads.baseCommit(project, "origin/main")).thenReturn("c1");
    when(processes.run(any(), any(), anyList()))
        .thenThrow(new IllegalStateException("Command timed out after PT20M"));

    assertThatThrownBy(() -> install.intoWorktree(repo))
        .isInstanceOf(SetupFailed.class)
        .hasMessageContaining("[api]")
        .hasMessageContaining("did not finish");
  }

  @Test
  @Tag("scenario:task-start/a-registry-refuses-the-credential")
  void raisesTheProjectsLostReachAndStopsNoStartWhereTheRegistryAnswers401() {
    when(reads.baseCommit(project, "origin/main")).thenReturn("c1");
    when(processes.run(any(), any(), anyList())).thenReturn(new Processes.Result(1, "", REFUSED));

    install.intoWorktree(repo);

    assertThat(reach.standing())
        .singleElement()
        .satisfies(lost -> {
          assertThat(lost.scope().project()).isEqualTo("api");
          assertThat(lost.scope().need()).isEqualTo(ReachNeed.OPTIONAL);
          assertThat(lost.driver()).isEqualTo("install");
        });
    assertThat(repo.worktreePath().resolve("node_modules")).doesNotExist();
    assertThat(markers.beside("installed-api")).doesNotExist();
  }

  @Test
  @Tag("scenario:task-start/a-registry-refuses-the-credential")
  void clearsTheLostReachWithoutRestartWhereTheNextRunIsGreen() {
    when(reads.baseCommit(project, "origin/main")).thenReturn("c1");
    when(processes.run(any(), any(), anyList()))
        .thenReturn(new Processes.Result(1, "", REFUSED), new Processes.Result(0, "", ""));
    install.intoWorktree(repo);

    install.intoWorktree(repo);

    assertThat(reach.standing()).isEmpty();
  }

  @Test
  @Tag("scenario:task-start/two-starts-at-once")
  void runsTheInstallOnceWhereTwoStartsOfOneProjectFollowEachOther() throws Exception {
    NewRepo second = repo.at(repo.worktreePath().resolveSibling("wt2"));
    Files.createDirectories(second.worktreePath());
    when(reads.baseCommit(project, "origin/main")).thenReturn("c1");
    when(processes.run(any(), any(), anyList())).thenReturn(new Processes.Result(0, "", ""));

    install.intoWorktree(repo);
    install.intoWorktree(second);

    verify(processes, times(1)).run(any(), any(), anyList());
    assertThat(second.worktreePath().resolve("node_modules").resolve("lib.js"))
        .hasContent("module");
  }

  @Test
  void runsNothingWhereTheProjectNamesNoInstallCommand() {
    NewRepo plain =
        new NewRepo(
            "api",
            TestProjectConfigBuilder.projectConfig().build(),
            project,
            repo.worktreePath(),
            project.resolve(".git"),
            "origin/main",
            "u",
            true);

    install.intoWorktree(plain);

    verifyNoInteractions(reads, processes);
  }
}
