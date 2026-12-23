package dev.jagt.orchestrator.startup;

import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.util.List;
import java.util.Map;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestRemoteProjectBuilder(@Nullable String codeHost, @Nullable String remote) {

  public static TestRemoteProjectBuilder remoteProject() {
    return new TestRemoteProjectBuilder(null, null);
  }

  public ProjectConfig build() {
    return new ProjectConfig(
        new ProjectConfig.Repository(
            "/repo/shop", List.of(), null, List.of(), List.of(), null, null, null),
        new ProjectConfig.Branches("main", "dev", remote, Map.of()),
        new ProjectConfig.CodeHost(
            codeHost,
            ProjectConfig.Naming.NONE,
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            ProjectConfig.Review.NONE),
        new ProjectConfig.Verify(List.of(), null, List.of()),
        new ProjectConfig.Setup(List.of(), null, List.of(), List.of(), null));
  }
}
