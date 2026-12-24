package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.util.List;
import java.util.Map;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestProjectConfigBuilder(
    ProjectConfig.Repository repository,
    String baseBranch,
    @Nullable String deployBranch,
    @Nullable String remote,
    Map<String, String> baseByMarker,
    @Nullable String codeHost,
    ProjectConfig.Verify verify,
    ProjectConfig.Setup setup) {

  public static TestProjectConfigBuilder projectConfig() {
    return new TestProjectConfigBuilder(
        new ProjectConfig.Repository(
            "/repo", List.of(), null, List.of(), List.of(), null, null, null),
        "origin/main",
        "dev",
        null,
        Map.of(),
        null,
        new ProjectConfig.Verify(List.of(), null, List.of()),
        ProjectConfig.Setup.NONE);
  }

  public TestProjectConfigBuilder withPath(String path) {
    return withRepository(
        new ProjectConfig.Repository(
            path,
            List.of(),
            repository.about(),
            List.of(),
            repository.protectedPaths(),
            null,
            null,
            null));
  }

  public TestProjectConfigBuilder withAbout(@Nullable String about) {
    return withRepository(
        new ProjectConfig.Repository(
            repository.path(),
            List.of(),
            about,
            List.of(),
            repository.protectedPaths(),
            null,
            null,
            null));
  }

  public TestProjectConfigBuilder withProtectedPaths(List<String> protectedPaths) {
    return withRepository(
        new ProjectConfig.Repository(
            repository.path(),
            List.of(),
            repository.about(),
            List.of(),
            protectedPaths,
            null,
            null,
            null));
  }

  public TestProjectConfigBuilder withVerifyCommand(List<String> command) {
    return withVerify(
        new ProjectConfig.Verify(
            command, verify.minutes(), verify.requiredChecks(), verify.reportTemplate()));
  }

  public TestProjectConfigBuilder withVerifyMinutes(@Nullable Integer minutes) {
    return withVerify(
        new ProjectConfig.Verify(
            verify.command(), minutes, verify.requiredChecks(), verify.reportTemplate()));
  }

  public TestProjectConfigBuilder withRequiredChecks(List<String> checks) {
    return withVerify(
        new ProjectConfig.Verify(
            verify.command(), verify.minutes(), checks, verify.reportTemplate()));
  }

  public TestProjectConfigBuilder withReportTemplate(List<String> sections) {
    return withVerify(
        new ProjectConfig.Verify(
            verify.command(), verify.minutes(), verify.requiredChecks(), sections));
  }

  public ProjectConfig build() {
    return new ProjectConfig(
        repository,
        new ProjectConfig.Branches(baseBranch, deployBranch, remote, baseByMarker),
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
