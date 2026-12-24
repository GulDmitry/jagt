package dev.jagt.orchestrator.adapter.codehost;

import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.nio.file.Path;
import java.util.List;
import lombok.With;

@With
public record TestHostSettingsBuilder(
    String key,
    Path repository,
    List<String> pipelineCommand,
    List<String> retryCommand,
    List<String> loginCommand,
    ProjectConfig.Writes writes,
    List<String> notesCommand,
    ProjectConfig.Review review) {

  public static TestHostSettingsBuilder hostSettings() {
    return new TestHostSettingsBuilder(
        "orchestrator.codeHost",
        Path.of("/repo/shop"),
        List.of(),
        List.of(),
        List.of(),
        ProjectConfig.Writes.NONE,
        List.of(),
        ProjectConfig.Review.NONE);
  }

  public HostSettings build() {
    return new HostSettings(
        "shop",
        key,
        repository,
        new ProjectConfig.CodeHost(
            null,
            ProjectConfig.Naming.NONE,
            pipelineCommand,
            retryCommand,
            loginCommand,
            writes,
            notesCommand,
            review));
  }
}
