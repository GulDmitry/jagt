package dev.jagt.orchestrator.surface.agent;

import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.util.List;
import java.util.Map;
import lombok.With;

@With
public record TestProjectConfigBuilder(
    String base, String deploy, String remote, List<String> protectedPaths) {

  public static TestProjectConfigBuilder projectConfig() {
    return new TestProjectConfigBuilder("main", "dev", "origin", List.of());
  }

  public ProjectConfig build() {
    return new ProjectConfig(
        new ProjectConfig.Repository(
            "/repo", List.of(), null, List.of(), protectedPaths, null, null, null),
        new ProjectConfig.Branches(base, deploy, remote, Map.of()),
        ProjectConfig.CodeHost.defaults(),
        new ProjectConfig.Verify(List.of(), null, List.of()),
        new ProjectConfig.Setup(List.of(), null, List.of(), List.of(), null));
  }
}
