package dev.jagt.orchestrator.adapter.codehost;

import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.ProjectConfig.Setup.Dependencies;
import java.util.List;
import java.util.Map;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestShopProjectBuilder(
    @Nullable String kind,
    List<String> pipelineCommand,
    List<String> verifyCommand,
    List<String> setupCommand,
    List<String> installCommand,
    List<ProjectConfig.CredentialCheck> credentialChecks,
    ProjectConfig.Review review,
    ProjectConfig.Writes writes) {

  public static TestShopProjectBuilder shopProject() {
    return new TestShopProjectBuilder(
        null,
        List.of(),
        List.of(),
        List.of(),
        List.of(),
        List.of(),
        ProjectConfig.Review.NONE,
        ProjectConfig.Writes.NONE);
  }

  public ProjectConfig build() {
    return new ProjectConfig(
        new ProjectConfig.Repository(
            "/repo/shop", List.of(), null, List.of(), List.of(), null, null, null),
        new ProjectConfig.Branches("origin/main", "dev", null, Map.of()),
        new ProjectConfig.CodeHost(
            kind,
            ProjectConfig.Naming.NONE,
            pipelineCommand,
            List.of(),
            List.of(),
            writes,
            List.of(),
            review),
        new ProjectConfig.Verify(verifyCommand, null, List.of()),
        new ProjectConfig.Setup(
            setupCommand,
            null,
            credentialChecks,
            List.of(),
            null,
            new Dependencies(installCommand, List.of()),
            List.of(),
            null));
  }
}
