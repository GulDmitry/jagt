package dev.jagt.orchestrator.service.git;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.session.SessionsConfig;
import dev.jagt.orchestrator.config.session.WorktreeConfig;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.testing.FakeHost;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import lombok.With;

@With
public record TestOrphanScanBuilder(Path root) {

  public OrchestratorPaths paths() {
    return new OrchestratorPaths(
        OrchestratorProperties.defaults()
            .withRoot(root.toString())
            .withData(root.toString())
            .withStateFile(root.resolve("state.json").toString()),
        FakeHost.machine());
  }

  public StateService state() {
    return stateService().withRoot(root).build();
  }

  public ConfigFile projects() throws IOException {
    Path repo = Files.createDirectories(root.resolve("demo-repo"));
    return ConfigFile.defaults()
        .withProjects(
            Map.of("demo", new ProjectConfig(repo.toString(), "origin/main", "dev", List.of())));
  }

  public ConfigFile config() throws IOException {
    return projects()
        .withSessions(
            new SessionsConfig(
                null, new WorktreeConfig(List.of("**/.env")), null, null, null, null, null));
  }
}
