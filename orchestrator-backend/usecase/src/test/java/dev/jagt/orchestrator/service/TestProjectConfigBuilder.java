package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.util.List;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestProjectConfigBuilder(
    String path,
    String baseBranch,
    @Nullable String deployBranch,
    @Nullable String remote,
    @Nullable String codeHost,
    ProjectConfig.Verify verify,
    ProjectConfig.Setup setup,
    List<String> protectedPaths) {

  public static TestProjectConfigBuilder projectConfig() {
    return new TestProjectConfigBuilder(
        "/repo",
        "origin/main",
        "dev",
        null,
        null,
        new ProjectConfig.Verify(List.of(), null, List.of()),
        ProjectConfig.Setup.NONE,
        List.of());
  }

  public TestProjectConfigBuilder withVerifyCommand(List<String> command) {
    return withVerify(new ProjectConfig.Verify(command, verify.minutes(), verify.requiredChecks()));
  }

  public TestProjectConfigBuilder withVerifyMinutes(@Nullable Integer minutes) {
    return withVerify(new ProjectConfig.Verify(verify.command(), minutes, verify.requiredChecks()));
  }

  public TestProjectConfigBuilder withRequiredChecks(List<String> checks) {
    return withVerify(new ProjectConfig.Verify(verify.command(), verify.minutes(), checks));
  }

  public ProjectConfig build() {
    return new ProjectConfig(
        new ProjectConfig.Repository(
            path, List.of(), null, List.of(), protectedPaths, null, null, null),
        new ProjectConfig.Branches(baseBranch, deployBranch, remote),
        new ProjectConfig.CodeHost(
            codeHost,
            ProjectConfig.Naming.NONE,
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            ProjectConfig.Review.NONE),
        verify,
        setup);
  }
}
