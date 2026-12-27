package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.declared.RunProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.git.WorktreeCommand;
import dev.jagt.orchestrator.service.session.AgentRoles;
import dev.jagt.orchestrator.service.worktree.briefing.SubAgentBriefing;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.ProjectConfig.Setup.Dependencies;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorktreeSetupTest {

  @TempDir private Path root;
  private final AgentRoles roles = mock(AgentRoles.class, RETURNS_DEEP_STUBS);
  private final ConfigService config = mock(ConfigService.class);
  private final SubAgentBriefing briefing = mock(SubAgentBriefing.class);
  private final Processes processes = mock(Processes.class);
  private final FakeWorktreeContainers containers = new FakeWorktreeContainers();
  private WorktreeSetup setup;
  private Path project;
  private Path worktree;
  private Path knowledge;
  private NewRepo repo;
  private NewRepo deployRepo;
  private Path apiWorktree;
  private Path registryWorktree;
  private NewRepo api;
  private NewRepo registry;

  @BeforeEach
  void setUp() throws Exception {
    when(roles.files().generatedFiles()).thenReturn(List.of());
    when(roles.files().statusExclusions()).thenReturn(List.of());
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults().withRoot(root.toString()).withData(root.toString()),
            FakeHost.machine());
    setup =
        new WorktreeSetup(
            roles,
            paths,
            config,
            new FreshWorktree(
                briefing, new WorktreeCommand(processes), containers, mock(ProjectInstall.class)),
            new WorktreeProvisioning(
                roles,
                paths,
                config,
                FakeHost.machine(),
                new RunProperties(List.of(), null, null, null)));
    project = Files.createDirectories(root.resolve("repo"));
    worktree = Files.createDirectories(root.resolve("ABC-1-repo"));
    knowledge = worktree.resolve("AGENTS.md");
    Path gitDir = Files.createDirectories(project.resolve(".git"));
    repo =
        new NewRepo(
            "repo",
            new ProjectConfig(project.toString(), "origin/main", null, List.of()),
            project,
            worktree,
            gitDir,
            "origin/main",
            "git@host:g/r.git",
            true);
    deployRepo =
        new NewRepo(
            "repo",
            new ProjectConfig(project.toString(), "origin/main", "dev", List.of()),
            project,
            worktree,
            gitDir,
            "origin/main",
            "git@host:g/r.git",
            true);
    Path apiProject = Files.createDirectories(root.resolve("api-repo"));
    apiWorktree = Files.createDirectories(root.resolve("ABC-1-api"));
    registryWorktree = Files.createDirectories(root.resolve("ABC-1-registry"));
    Path registryProject = Files.createDirectories(root.resolve("registry-repo"));
    api =
        new NewRepo(
            "api",
            new ProjectConfig(apiProject.toString(), "origin/main", null, List.of()),
            apiProject,
            apiWorktree,
            Files.createDirectories(apiProject.resolve(".git")),
            "origin/main",
            "u",
            true);
    registry =
        new NewRepo(
            "registry",
            new ProjectConfig(registryProject.toString(), "origin/main", null, List.of()),
            registryProject,
            registryWorktree,
            Files.createDirectories(registryProject.resolve(".git")),
            "origin/main",
            "u",
            false);
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(roles.files().systemKnowledgeFile(worktree)).thenReturn(knowledge);
    when(roles.files().systemKnowledgeFile(registryWorktree))
        .thenReturn(registryWorktree.resolve("AGENTS.md"));
    when(briefing.of(any(), any(), any(), any(), any(), any(), any())).thenReturn("the briefing");
  }

  @Nested
  class BriefingPlacement {
    @Test
    void handsTheTaskItsInstructionsAndItsBriefingInTheWorktreeOfTheRepositoryTheSessionRunsIn()
        throws Exception {
      NewTask request = NewTask.builder("ABC-1", "repo").instructions("Implement ABC-1.").build();

      setup.fill(request, repo, List.of(repo));

      assertThat(worktree.resolve("task_request.md")).hasContent("Implement ABC-1.");
      assertThat(knowledge).hasContent("the briefing");
    }

    @Test
    void writesNoInstructionsIntoTheWorktreeOfRepositoryTheSessionDoesNotRunIn() throws Exception {
      NewRepo notPrimary = repo.besideTheSession();
      NewTask request = NewTask.builder("ABC-1", "repo").instructions("Implement ABC-1.").build();

      setup.fill(request, notPrimary, List.of(notPrimary));

      assertThat(worktree.resolve("task_request.md")).doesNotExist();
    }

    @Test
    void writesNoInstructionsWhereTheTaskCarriesNone() throws Exception {
      NewTask request = NewTask.builder("ABC-1", "repo").instructions(" ").build();

      setup.fill(request, repo, List.of(repo));

      assertThat(worktree.resolve("task_request.md")).doesNotExist();
    }

    @Test
    void rewritesHeldWorktreesBriefingWhereJagtWroteItRatherThanAskingForFreshName()
        throws Exception {
      when(roles.files().systemKnowledgeFile(apiWorktree))
          .thenThrow(new IllegalStateException("no name left"));
      when(roles.files().briefedFile(apiWorktree))
          .thenReturn(apiWorktree.resolve("CLAUDE.local.md"));
      when(briefing.of(any(), any(), any(), any(), any(), any(), any()))
          .thenReturn("api sees both");

      setup.attach(NewTask.builder("ABC-1", "registry").build(), registry, List.of(api, registry));

      assertThat(apiWorktree.resolve("CLAUDE.local.md")).hasContent("api sees both");
    }

    @Test
    void writesTheBriefingOfEveryWorktreeAgainForTheSetThatHoldsTheAddedRepository()
        throws Exception {
      when(roles.files().briefedFile(apiWorktree)).thenReturn(apiWorktree.resolve("AGENTS.md"));
      when(briefing.of(any(), eq(api), eq(List.of(api, registry)), any(), any(), any(), any()))
          .thenReturn("api sees both");
      when(briefing.of(any(), eq(registry), eq(List.of(api, registry)), any(), any(), any(), any()))
          .thenReturn("registry sees both");

      setup.attach(NewTask.builder("ABC-1", "registry").build(), registry, List.of(api, registry));

      assertThat(apiWorktree.resolve("AGENTS.md")).hasContent("api sees both");
      assertThat(registryWorktree.resolve("AGENTS.md")).hasContent("registry sees both");
    }

    @Test
    void plansInTheTaskFolderThatHoldsNoGit() {
      Path folder = root.resolve("tasks/ABC-1/scratch");
      when(roles.files().systemKnowledgeFile(folder)).thenReturn(folder.resolve("AGENTS.md"));
      when(briefing.ofScratch(any(), any(), any(), any(), any()))
          .thenReturn("the scratch briefing");

      Path session =
          setup.scratch(NewTask.unplacedBuilder("ABC-1").instructions("Plan ABC-1.").build());

      verify(roles.provisioning()).provisionWorktree(any());
      assertThat(session).isEqualTo(folder);
      assertThat(folder.resolve(".git")).doesNotExist();
      assertThat(folder.resolve("AGENTS.md")).hasContent("the scratch briefing");
      assertThat(folder.resolve("task_request.md")).hasContent("Plan ABC-1.");
    }
  }

  @Nested
  class DeployAndRepoAccess {
    @Test
    void letsTheSessionReachTheDeployWorktreeItsConflictsWouldWaitIn() throws Exception {
      setup.fill(NewTask.builder("ABC-1", "repo").build(), deployRepo, List.of(deployRepo));

      verify(roles.provisioning())
          .admit(worktree, root.resolve("tasks/ABC-1/worktrees/repo-deploy"));
    }

    @Test
    void letsTheSessionEditTheWorktreeOfRepositoryAddedToItsTask() throws Exception {
      when(roles.files().briefedFile(apiWorktree)).thenReturn(apiWorktree.resolve("AGENTS.md"));

      setup.attach(NewTask.builder("ABC-1", "registry").build(), registry, List.of(api, registry));

      verify(roles.provisioning()).admit(apiWorktree, registryWorktree);
    }

    @Test
    void namesTheStackOfRepositoryAddedToItsTaskAfterTheSessionStarted() throws Exception {
      when(roles.files().briefedFile(apiWorktree)).thenReturn(apiWorktree.resolve("AGENTS.md"));

      setup.attach(NewTask.builder("ABC-1", "registry").build(), registry, List.of(api, registry));

      assertThat(containers.recorded().named()).containsOnlyOnce(registryWorktree);
    }

    @Test
    void namesTheStackOfTheWorktreeItCutsForTheTask() throws Exception {
      setup.fill(NewTask.builder("ABC-1", "repo").build(), repo, List.of(repo));

      assertThat(containers.recorded().named()).containsExactly(worktree);
    }
  }

  @Nested
  class FileEquipping {
    @Test
    void equipsFreshWorktreeWithTheProjectsUntrackedFilesAndTheGuardsThatKeepItSafe()
        throws Exception {
      Files.writeString(
          Files.createDirectories(project.resolve(".vscode")).resolve("settings.json"), "{}");
      Files.writeString(Files.createDirectories(project.resolve("app")).resolve(".env"), "KEY=1");

      setup.fill(NewTask.builder("ABC-1", "repo").build(), repo, List.of(repo));

      assertThat(worktree.resolve(".vscode/settings.json")).hasContent("{}");
      assertThat(worktree.resolve("app/.env")).hasContent("KEY=1");
      assertThat(worktree.resolve(".jagt/hooks/pre-push")).exists();
      assertThat(repo.gitCommonDir().resolve("info/exclude")).content().contains("task_context.md");
      verify(roles.provisioning()).provisionWorktree(any());
    }

    @Test
    void copiesGitignoredFilesFromTheProjectsLocalFilesFolderIntoTheWorktreeOfCloneFolder()
        throws Exception {
      Path localFiles = Files.createDirectories(root.resolve("secrets"));
      Files.writeString(localFiles.resolve(".env"), "KEY=2");
      NewRepo clone =
          new NewRepo(
              "repo",
              new ProjectConfig(
                  new ProjectConfig.Repository(
                      project.toString(),
                      List.of(),
                      null,
                      List.of(),
                      List.of(),
                      null,
                      localFiles.toString(),
                      null),
                  new ProjectConfig.Branches("origin/main", null, null, Map.of()),
                  ProjectConfig.CodeHost.defaults(),
                  new ProjectConfig.Verify(List.of(), null, List.of()),
                  ProjectConfig.Setup.NONE),
              project,
              worktree,
              repo.gitCommonDir(),
              "origin/main",
              "u",
              true);

      setup.fill(NewTask.builder("ABC-1", "repo").build(), clone, List.of(clone));

      assertThat(worktree.resolve(".env")).hasContent("KEY=2");
    }

    @Test
    void copiesTheBasesLocalFilesAgainOverWhatTheWorktreeHolds() throws Exception {
      Files.writeString(project.resolve(".env"), "KEY=new");
      Files.writeString(worktree.resolve(".env"), "KEY=old");

      var done = setup.refreshLocalFiles(repo.config(), worktree, Set.of());

      assertThat(done.copied()).isEqualTo(1);
      assertThat(worktree.resolve(".env")).hasContent("KEY=new");
    }

    @Test
    void keepsTheSessionsEditOfTheFileTrackedWhenItRefreshesTheBasesLocalFiles() throws Exception {
      Files.writeString(project.resolve(".env"), "KEY=base");
      Files.writeString(worktree.resolve(".env"), "KEY=edited");

      var done = setup.refreshLocalFiles(repo.config(), worktree, Set.of(".env"));

      assertThat(done.skipped()).isEqualTo(1);
      assertThat(done.copied()).isZero();
      assertThat(worktree.resolve(".env")).hasContent("KEY=edited");
    }

    @Test
    void runsTheProjectsSetupCommandInTheWorktree() throws Exception {
      NewRepo seeded =
          new NewRepo(
              "repo",
              TestProjectConfigBuilder.projectConfig()
                  .withPath(project.toString())
                  .withSetup(
                      new ProjectConfig.Setup(
                          List.of("seed", "{worktree}"),
                          null,
                          List.of(),
                          List.of(),
                          null,
                          Dependencies.NONE,
                          List.of(),
                          null))
                  .build(),
              project,
              worktree,
              repo.gitCommonDir(),
              "origin/main",
              "u",
              true);
      when(processes.run(any(), any(), anyList())).thenReturn(new Processes.Result(0, "", ""));

      setup.setUp(NewTask.builder("ABC-1", "repo").build(), seeded);

      verify(processes).run(eq(worktree), any(), eq(List.of("seed", worktree.toString())));
    }
  }
}
