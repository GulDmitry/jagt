package dev.jagt.orchestrator.job.housekeeping;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.session.SessionsConfig;
import dev.jagt.orchestrator.config.session.WorktreeConfig;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.git.OrphanScan;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import lombok.With;

@With
public record TestWorktreeOrphanScannerBuilder(Path repo, List<String> copyGlobs) {

  public static TestWorktreeOrphanScannerBuilder worktreeOrphanScanner() {
    return new TestWorktreeOrphanScannerBuilder(Path.of("/demo-repo"), List.of("**/.env"));
  }

  public ConfigFile config() {
    return ConfigFile.defaults()
        .withProjects(
            Map.of("demo", new ProjectConfig(repo.toString(), "origin/main", "dev", List.of())))
        .withSessions(
            new SessionsConfig(null, new WorktreeConfig(copyGlobs), null, null, null, null, null));
  }

  public WorktreeOrphanScanner build(
      ConfigService config,
      StateService state,
      OrchestratorPaths paths,
      Notifications notifications) {
    return new WorktreeOrphanScanner(
        new OrphanScan(config, state, paths), new HuskSweep(), notifications);
  }
}
