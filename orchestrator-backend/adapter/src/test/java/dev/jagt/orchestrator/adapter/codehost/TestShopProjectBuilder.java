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
    ProjectConfig.Setup setup,
    ProjectConfig.Review review,
    ProjectConfig.Writes writes) {

  public static TestShopProjectBuilder shopProject() {
    return new TestShopProjectBuilder(
        null,
        List.of(),
        List.of(),
        ProjectConfig.Setup.NONE,
        ProjectConfig.Review.NONE,
        ProjectConfig.Writes.NONE);
  }

  public TestShopProjectBuilder withSetupCommand(List<String> setupCommand) {
    return withSetup(
        new ProjectConfig.Setup(
            setupCommand,
            null,
            setup.credentialChecks(),
            List.of(),
            null,
            setup.install(),
            setup.teardownCommand(),
            null));
  }

  public TestShopProjectBuilder withInstallCommand(List<String> installCommand) {
    return withSetup(
        new ProjectConfig.Setup(
            setup.command(),
            null,
            setup.credentialChecks(),
            List.of(),
            null,
            new Dependencies(installCommand, List.of()),
            setup.teardownCommand(),
            null));
  }

  public TestShopProjectBuilder withTeardownCommand(List<String> teardownCommand) {
    return withSetup(
        new ProjectConfig.Setup(
            setup.command(),
            null,
            setup.credentialChecks(),
            List.of(),
            null,
            setup.install(),
            teardownCommand,
            null));
  }

  public TestShopProjectBuilder withCredentialChecks(
      List<ProjectConfig.CredentialCheck> credentialChecks) {
    return withSetup(
        new ProjectConfig.Setup(
            setup.command(),
            null,
            credentialChecks,
            List.of(),
            null,
            setup.install(),
            setup.teardownCommand(),
            null));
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
        setup);
  }
}
