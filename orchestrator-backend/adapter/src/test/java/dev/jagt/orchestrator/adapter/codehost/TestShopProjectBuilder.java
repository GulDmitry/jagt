package dev.jagt.orchestrator.adapter.codehost;

import dev.jagt.orchestrator.task.repo.ProjectConfig;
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
    List<String> postCommand,
    List<ProjectConfig.CredentialCheck> credentialChecks,
    List<String> reviewBots) {

  public static TestShopProjectBuilder shopProject() {
    return new TestShopProjectBuilder(
        null, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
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
            List.of(),
            List.of(),
            new ProjectConfig.Review(List.of(), List.of(), postCommand, reviewBots)),
        new ProjectConfig.Verify(verifyCommand, null, List.of()),
        new ProjectConfig.Setup(
            setupCommand, null, credentialChecks, List.of(), null, installCommand, List.of()));
  }
}
