package dev.jagt.orchestrator.service.git;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.worktree.LsofWorktreeProcesses;
import dev.jagt.orchestrator.adapter.worktree.NoWorktreeContainers;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class GitServicesModel {

  private GitServicesModel() {}

  public static DeployWorktreePaths worktreePaths(Path root) {
    ConfigService config = mock(ConfigService.class);
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "repo", configured(root, "repo"),
                        "api", configured(root, "api"),
                        "web", configured(root, "web"))));
    return new DeployWorktreePaths(
        config,
        new OrchestratorPaths(
            OrchestratorProperties.defaults()
                .withRoot(root.toString())
                .withData(root.resolve("data").toString()),
            FakeHost.machine()));
  }

  private static ProjectConfig configured(Path root, String name) {
    return new ProjectConfig(root.resolve(name).toString(), "origin/main", "dev", List.of());
  }

  public static GitCommands commands(Processes runner) {
    return new GitCommands(
        runner, _ -> Optional.empty(), new TransportReach(new ReachLedger(), runner));
  }

  public static WorktreeRemoval removal(GitCommands commands, Processes runner) {
    return new WorktreeRemoval(
        commands, new LsofWorktreeProcesses(runner), new NoWorktreeContainers());
  }

  public static WorktreeCreation creation(GitCommands commands, Processes runner) {
    WorktreeRemoval removal = removal(commands, runner);
    BranchQueries queries = new BranchQueries(commands);
    CheckoutFreeing freeing = new CheckoutFreeing(commands, queries);
    WorktreeCuts cuts = new WorktreeCuts(commands, removal);
    BranchSync sync = new BranchSync(commands, queries);
    return new WorktreeCreation(
        commands,
        queries,
        freeing,
        cuts,
        new WorktreeResumption(commands, freeing, sync, cuts, removal));
  }

  public static WorktreeDisposal disposal(GitCommands commands, Processes runner) {
    return new WorktreeDisposal(
        commands,
        FakeHost.machine(),
        removal(commands, runner),
        new WorktreeTeardown(new WorktreeCommand(runner)));
  }

  public static RepositoryReads reads(GitCommands commands, Processes runner) {
    return new RepositoryReads(commands, FakeHost.machine(), removal(commands, runner));
  }

  public static void freshWorktree(Processes runner, Path repo, Path worktree) {
    creation(commands(runner), runner)
        .createWorktree(repo, worktree, "ABC-1", "origin/main", BranchStrategy.FRESH);
  }
}
